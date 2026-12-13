package com.fredy.auth_service.controller;

import com.fredy.auth_service.dto.ChangePasswordRequest;
import com.fredy.auth_service.dto.CreateUserRequest;
import com.fredy.auth_service.dto.LoginRequest;
import com.fredy.auth_service.dto.LoginResponse;
import com.fredy.auth_service.dto.ResetPasswordRequest;
import com.fredy.auth_service.dto.UserResponse;
import com.fredy.auth_service.service.LoginService;
import com.fredy.auth_service.service.UserAdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final LoginService loginService;
    private final UserAdminService userAdminService;

    public AuthController(LoginService loginService, UserAdminService userAdminService) {
        this.loginService = loginService;
        this.userAdminService = userAdminService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(loginService.login(request));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest request) {
        loginService.changePassword(authentication.getName(), request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/admin/users")
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userAdminService.create(request));
    }

    @PostMapping("/admin/users/{username}/reset-password")
    public ResponseEntity<Void> resetPassword(
            @PathVariable String username,
            @Valid @RequestBody ResetPasswordRequest request) {
        userAdminService.resetPassword(username, request.temporaryPassword());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/admin/users/{username}/disable")
    public ResponseEntity<Void> disable(@PathVariable String username) {
        userAdminService.disable(username);
        return ResponseEntity.noContent().build();
    }
}
