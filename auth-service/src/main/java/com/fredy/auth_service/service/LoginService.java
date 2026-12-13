package com.fredy.auth_service.service;

import com.fredy.auth_service.client.EmployeeDirectoryClient;
import com.fredy.auth_service.client.EmployeeInfo;
import com.fredy.auth_service.dto.ChangePasswordRequest;
import com.fredy.auth_service.dto.LoginRequest;
import com.fredy.auth_service.dto.LoginResponse;
import com.fredy.auth_service.entity.AppUser;
import com.fredy.auth_service.repository.AppUserRepository;
import com.fredy.auth_service.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;

@Service
public class LoginService {
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final AuthenticationManager authenticationManager;
    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmployeeDirectoryClient employeeDirectory;

    public LoginService(
            AuthenticationManager authenticationManager,
            AppUserRepository repository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            EmployeeDirectoryClient employeeDirectory) {
        this.authenticationManager = authenticationManager;
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.employeeDirectory = employeeDirectory;
    }

    public LoginResponse login(LoginRequest request) {
        AppUser user = repository.findByUsername(request.username().trim()).orElse(null);
        if (user != null && isLocked(user)) {
            throw new BadCredentialsException("Cuenta bloqueada temporalmente");
        }
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
            AppUser authenticated = repository.findByUsername(authentication.getName())
                    .orElseThrow(() -> new IllegalStateException("Usuario autenticado sin registro"));
            requireActiveEmployee(authenticated);

            authenticated.setFailedAttempts(0);
            authenticated.setLockedUntil(null);
            authenticated.setLastLoginAt(Instant.now());
            repository.save(authenticated);

            String token = jwtService.issue(
                    authenticated.getUsername(),
                    authenticated.getRole(),
                    authenticated.getOfficeCode(),
                    authenticated.getOfficeId(),
                    authenticated.getTokenVersion());
            return new LoginResponse(
                    token,
                    authenticated.getRole(),
                    authenticated.getOfficeCode(),
                    authenticated.isMustChangePassword());
        } catch (AuthenticationException exception) {
            registerFailure(user);
            throw exception;
        }
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        AppUser user = repository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("La contraseña actual no es correcta");
        }
        if (request.currentPassword().equals(request.newPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "La nueva contraseña debe ser diferente");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        user.setPasswordChangedAt(Instant.now());
        user.setTokenVersion(user.getTokenVersion() + 1);
        repository.save(user);
    }

    private void requireActiveEmployee(AppUser user) {
        if (user.getEmployeeId() == null) {
            return;
        }
        EmployeeInfo employee = employeeDirectory.findById(user.getEmployeeId());
        if (!employee.active()) {
            throw new BadCredentialsException("El empleado está dado de baja");
        }
    }

    private boolean isLocked(AppUser user) {
        return user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now());
    }

    private void registerFailure(AppUser user) {
        if (user == null) {
            return;
        }
        user.setFailedAttempts(user.getFailedAttempts() + 1);
        if (user.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
            user.setLockedUntil(Instant.now().plus(LOCK_DURATION));
            user.setFailedAttempts(0);
        }
        repository.save(user);
    }
}
