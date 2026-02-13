package org.opencms.microservices.auth.service;

import org.opencms.microservices.auth.dto.CreateUserRequest;
import org.opencms.microservices.auth.dto.PermissionCheckResponse;
import org.opencms.microservices.auth.dto.UpdateUserRequest;
import org.opencms.microservices.auth.dto.UserDto;
import org.opencms.microservices.auth.model.CmsGroupEntity;
import org.opencms.microservices.auth.model.CmsGroupUserEntity;
import org.opencms.microservices.auth.model.CmsUserEntity;
import org.opencms.microservices.auth.repository.GroupRepository;
import org.opencms.microservices.auth.repository.GroupUserRepository;
import org.opencms.microservices.auth.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class UserManagementService {

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final GroupUserRepository groupUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final EventService eventService;

    public UserManagementService(UserRepository userRepository, GroupRepository groupRepository,
                                  GroupUserRepository groupUserRepository, PasswordEncoder passwordEncoder,
                                  EventService eventService) {
        this.userRepository = userRepository;
        this.groupRepository = groupRepository;
        this.groupUserRepository = groupUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.eventService = eventService;
    }

    public UserDto getUserById(String userId) {
        CmsUserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));
        return toUserDto(user);
    }

    @Transactional
    public UserDto createUser(CreateUserRequest request) {
        if (userRepository.existsByUserName(request.getUserName())) {
            throw new RuntimeException("User already exists: " + request.getUserName());
        }

        CmsUserEntity user = new CmsUserEntity();
        user.setUserId(UUID.randomUUID().toString());
        user.setUserName(request.getUserName());
        user.setUserPassword("{bcrypt}" + passwordEncoder.encode(request.getPassword()));
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(request.getEmail());
        user.setOrganizationalUnit(
                request.getOrganizationalUnit() != null ? request.getOrganizationalUnit() : "/");
        user.setFlags(0);
        user.setDateCreated(System.currentTimeMillis());

        userRepository.save(user);

        if (request.getGroupIds() != null) {
            for (String groupId : request.getGroupIds()) {
                CmsGroupUserEntity membership = new CmsGroupUserEntity();
                membership.setGroupId(groupId);
                membership.setUserId(user.getUserId());
                membership.setFlags(0);
                groupUserRepository.save(membership);
            }
        }

        eventService.publishUserCreated(user.getUserId(), user.getUserName());
        return toUserDto(user);
    }

    @Transactional
    public UserDto updateUser(String userId, UpdateUserRequest request) {
        CmsUserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));

        if (request.getFirstName() != null) {
            user.setFirstName(request.getFirstName());
        }
        if (request.getLastName() != null) {
            user.setLastName(request.getLastName());
        }
        if (request.getEmail() != null) {
            user.setEmail(request.getEmail());
        }
        if (request.getPassword() != null) {
            user.setUserPassword("{bcrypt}" + passwordEncoder.encode(request.getPassword()));
        }
        if (request.getEnabled() != null) {
            user.setFlags(request.getEnabled() ? (user.getFlags() & ~1) : (user.getFlags() | 1));
        }

        userRepository.save(user);
        eventService.publishUserModified(user.getUserId(), user.getUserName());
        return toUserDto(user);
    }

    @Transactional
    public void deleteUser(String userId) {
        CmsUserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));

        List<CmsGroupUserEntity> memberships = groupUserRepository.findByUserId(userId);
        groupUserRepository.deleteAll(memberships);
        userRepository.delete(user);

        eventService.publishUserDeleted(userId, user.getUserName());
    }

    public PermissionCheckResponse checkPermissions(String userId, String resourcePath) {
        PermissionCheckResponse response = new PermissionCheckResponse(userId, resourcePath, false);

        Optional<CmsUserEntity> userOpt = userRepository.findById(userId);
        if (userOpt.isEmpty()) {
            return response;
        }

        CmsUserEntity user = userOpt.get();
        if (user.getFlags() != null && (user.getFlags() & 512) != 0) {
            response.setPermitted(true);
            response.setGrantedPermissions(Set.of("READ", "WRITE", "CONTROL", "DIRECT_PUBLISH"));
            return response;
        }

        List<CmsGroupUserEntity> memberships = groupUserRepository.findByUserId(userId);
        List<String> groupNames = memberships.stream()
                .map(CmsGroupUserEntity::getGroupId)
                .map(groupRepository::findById)
                .filter(Optional::isPresent)
                .map(opt -> opt.get().getGroupName())
                .toList();

        boolean isAdmin = groupNames.stream().anyMatch(name -> name.contains("Administrators"));
        if (isAdmin) {
            response.setPermitted(true);
            response.setGrantedPermissions(Set.of("READ", "WRITE", "CONTROL"));
            return response;
        }

        response.setPermitted(true);
        response.setGrantedPermissions(Set.of("READ"));
        return response;
    }

    public void assignRoles(String userId, List<String> roleGroupIds) {
        for (String groupId : roleGroupIds) {
            if (!groupUserRepository.existsByGroupIdAndUserId(groupId, userId)) {
                CmsGroupUserEntity membership = new CmsGroupUserEntity();
                membership.setGroupId(groupId);
                membership.setUserId(userId);
                membership.setFlags(0);
                groupUserRepository.save(membership);
            }
        }
    }

    private UserDto toUserDto(CmsUserEntity user) {
        UserDto dto = new UserDto();
        dto.setUserId(user.getUserId());
        dto.setUserName(user.getUserName());
        dto.setFirstName(user.getFirstName());
        dto.setLastName(user.getLastName());
        dto.setEmail(user.getEmail());
        dto.setOrganizationalUnit(user.getOrganizationalUnit());
        dto.setEnabled(user.isEnabled());

        List<CmsGroupUserEntity> memberships = groupUserRepository.findByUserId(user.getUserId());
        List<String> groups = memberships.stream()
                .map(CmsGroupUserEntity::getGroupId)
                .map(groupRepository::findById)
                .filter(Optional::isPresent)
                .map(opt -> opt.get().getGroupName())
                .collect(Collectors.toList());
        dto.setGroups(groups);
        dto.setRoles(groups);

        return dto;
    }
}
