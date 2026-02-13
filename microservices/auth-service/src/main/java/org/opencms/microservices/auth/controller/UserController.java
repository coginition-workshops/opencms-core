package org.opencms.microservices.auth.controller;

import jakarta.validation.Valid;
import org.opencms.microservices.auth.dto.CreateUserRequest;
import org.opencms.microservices.auth.dto.PermissionCheckResponse;
import org.opencms.microservices.auth.dto.UpdateUserRequest;
import org.opencms.microservices.auth.dto.UserDto;
import org.opencms.microservices.auth.service.UserManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/auth")
public class UserController {

    private final UserManagementService userManagementService;

    public UserController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<UserDto> getUser(@PathVariable String userId) {
        UserDto user = userManagementService.getUserById(userId);
        return ResponseEntity.ok(user);
    }

    @PostMapping("/user")
    public ResponseEntity<UserDto> createUser(@Valid @RequestBody CreateUserRequest request) {
        UserDto user = userManagementService.createUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    @PutMapping("/user/{userId}")
    public ResponseEntity<UserDto> updateUser(@PathVariable String userId,
                                               @Valid @RequestBody UpdateUserRequest request) {
        UserDto user = userManagementService.updateUser(userId, request);
        return ResponseEntity.ok(user);
    }

    @DeleteMapping("/user/{userId}")
    public ResponseEntity<Void> deleteUser(@PathVariable String userId) {
        userManagementService.deleteUser(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/permissions/{userId}/{resourcePath}")
    public ResponseEntity<PermissionCheckResponse> checkPermissions(
            @PathVariable String userId,
            @PathVariable String resourcePath) {
        PermissionCheckResponse response = userManagementService.checkPermissions(userId, resourcePath);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/roles/{userId}")
    public ResponseEntity<Void> assignRoles(@PathVariable String userId,
                                             @RequestBody List<String> roleGroupIds) {
        userManagementService.assignRoles(userId, roleGroupIds);
        return ResponseEntity.ok().build();
    }
}
