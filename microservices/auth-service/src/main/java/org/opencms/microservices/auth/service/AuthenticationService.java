package org.opencms.microservices.auth.service;

import io.jsonwebtoken.Claims;
import org.opencms.microservices.auth.dto.LoginRequest;
import org.opencms.microservices.auth.dto.LoginResponse;
import org.opencms.microservices.auth.dto.TokenValidationResponse;
import org.opencms.microservices.auth.dto.UserDto;
import org.opencms.microservices.auth.model.CmsGroupEntity;
import org.opencms.microservices.auth.model.CmsGroupUserEntity;
import org.opencms.microservices.auth.model.CmsUserEntity;
import org.opencms.microservices.auth.repository.GroupRepository;
import org.opencms.microservices.auth.repository.GroupUserRepository;
import org.opencms.microservices.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AuthenticationService {

    private static final String REVOKED_TOKEN_PREFIX = "revoked:token:";
    private static final int FLAG_ROLE_ROOT_ADMIN = 512;

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final GroupUserRepository groupUserRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final RedisTemplate<String, Object> redisTemplate;
    private final EventService eventService;

    @Value("${opencms.jwt.access-token-validity-ms:3600000}")
    private long accessTokenValidityMs;

    public AuthenticationService(UserRepository userRepository, GroupRepository groupRepository,
                                  GroupUserRepository groupUserRepository, JwtService jwtService,
                                  PasswordEncoder passwordEncoder, RedisTemplate<String, Object> redisTemplate,
                                  EventService eventService) {
        this.userRepository = userRepository;
        this.groupRepository = groupRepository;
        this.groupUserRepository = groupUserRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.redisTemplate = redisTemplate;
        this.eventService = eventService;
    }

    public LoginResponse login(LoginRequest request) {
        CmsUserEntity user = userRepository.findByUserName(request.getUserName())
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));

        if (!user.isEnabled()) {
            throw new BadCredentialsException("Account is disabled");
        }

        if (!verifyPassword(request.getPassword(), user.getUserPassword())) {
            throw new BadCredentialsException("Invalid credentials");
        }

        user.setLastLogin(System.currentTimeMillis());
        userRepository.save(user);

        List<String> roles = resolveRoles(user);
        UserDto userDto = toUserDto(user, roles);

        String accessToken = jwtService.generateAccessToken(
                user.getUserId(), user.getUserName(),
                "/sites/default", "Offline", "en", roles);
        String refreshToken = jwtService.generateRefreshToken(user.getUserId());

        eventService.publishUserLoggedIn(user.getUserId(), user.getUserName());

        return new LoginResponse(accessToken, refreshToken, accessTokenValidityMs / 1000, userDto);
    }

    public void logout(String token) {
        if (token != null && jwtService.validateToken(token)) {
            String userId = jwtService.getUserIdFromToken(token);
            redisTemplate.opsForValue().set(
                    REVOKED_TOKEN_PREFIX + token,
                    "revoked",
                    Duration.ofMillis(accessTokenValidityMs));
            eventService.publishUserLoggedOut(userId);
        }
    }

    public TokenValidationResponse validateToken(String token) {
        TokenValidationResponse response = new TokenValidationResponse();

        if (token == null || !jwtService.validateToken(token)) {
            response.setValid(false);
            return response;
        }

        Boolean isRevoked = redisTemplate.hasKey(REVOKED_TOKEN_PREFIX + token);
        if (Boolean.TRUE.equals(isRevoked)) {
            response.setValid(false);
            return response;
        }

        Claims claims = jwtService.parseToken(token);
        response.setValid(true);
        response.setUserId(claims.getSubject());
        response.setUserName(claims.get("userName", String.class));
        response.setSiteRoot(claims.get("siteRoot", String.class));
        response.setProjectName(claims.get("project", String.class));
        response.setLocale(claims.get("locale", String.class));
        @SuppressWarnings("unchecked")
        List<String> roles = claims.get("roles", List.class);
        response.setRoles(roles);

        return response;
    }

    private boolean verifyPassword(String rawPassword, String storedHash) {
        if (storedHash.startsWith("{bcrypt}")) {
            return passwordEncoder.matches(rawPassword, storedHash.substring("{bcrypt}".length()));
        }
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(rawPassword.getBytes());
            String md5Hex = HexFormat.of().formatHex(digest);
            return storedHash.equalsIgnoreCase(md5Hex);
        } catch (NoSuchAlgorithmException e) {
            return passwordEncoder.matches(rawPassword, storedHash);
        }
    }

    private List<String> resolveRoles(CmsUserEntity user) {
        List<CmsGroupUserEntity> memberships = groupUserRepository.findByUserId(user.getUserId());
        List<String> groupNames = memberships.stream()
                .map(CmsGroupUserEntity::getGroupId)
                .map(groupRepository::findById)
                .filter(java.util.Optional::isPresent)
                .map(opt -> opt.get().getGroupName())
                .collect(Collectors.toList());

        List<String> roles = new java.util.ArrayList<>(groupNames);

        if (user.getFlags() != null && (user.getFlags() & FLAG_ROLE_ROOT_ADMIN) != 0) {
            roles.add("ROOT_ADMIN");
        }

        if (groupNames.stream().anyMatch(name -> name.contains("Administrators"))) {
            roles.add("WORKPLACE_USER");
            roles.add("VFS_MANAGER");
        }

        return roles;
    }

    private UserDto toUserDto(CmsUserEntity user, List<String> roles) {
        UserDto dto = new UserDto();
        dto.setUserId(user.getUserId());
        dto.setUserName(user.getUserName());
        dto.setFirstName(user.getFirstName());
        dto.setLastName(user.getLastName());
        dto.setEmail(user.getEmail());
        dto.setOrganizationalUnit(user.getOrganizationalUnit());
        dto.setEnabled(user.isEnabled());
        dto.setRoles(roles);
        return dto;
    }
}
