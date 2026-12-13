package com.fredy.auth_service.service;

import com.fredy.auth_service.client.EmployeeDirectoryClient;
import com.fredy.auth_service.client.EmployeeInfo;
import com.fredy.auth_service.dto.CreateUserRequest;
import com.fredy.auth_service.dto.UserResponse;
import com.fredy.auth_service.entity.AppUser;
import com.fredy.auth_service.repository.AppUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class UserAdminService {
    private static final Set<String> PRIVILEGED_ROLES = Set.of(
            "GERENTE_RIESGO",
            "ADMINISTRADOR_RRHH");
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9._-]{3,100}$");

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final EmployeeDirectoryClient employeeDirectory;

    public UserAdminService(
            AppUserRepository repository,
            PasswordEncoder passwordEncoder,
            EmployeeDirectoryClient employeeDirectory) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.employeeDirectory = employeeDirectory;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        EmployeeInfo employee = employeeDirectory.findById(request.employeeId());
        if (!employee.active()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "El empleado está dado de baja");
        }
        if (PRIVILEGED_ROLES.contains(employee.role())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Ese rol debe aprovisionarse por un proceso privilegiado");
        }
        if (repository.findByEmployeeId(employee.id()).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "El empleado ya tiene una cuenta de acceso");
        }
        String username = normalizeUsername(request.username(), employee.documentNumber());
        if (repository.existsByUsername(username)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "El nombre de usuario ya está en uso");
        }

        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.temporaryPassword()));
        user.setRole(employee.role());
        user.setOfficeId(employee.officeId());
        user.setOfficeCode(employee.officeCode());
        user.setEmployeeId(employee.id());
        user.setEnabled(true);
        user.setMustChangePassword(true);
        user.setTokenVersion(0);
        return UserResponse.from(repository.save(user));
    }

    @Transactional
    public void resetPassword(String username, String temporaryPassword) {
        AppUser user = requireUser(username);
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setPasswordChangedAt(Instant.now());
        user.setTokenVersion(user.getTokenVersion() + 1);
        repository.save(user);
    }

    @Transactional
    public void disable(String username) {
        AppUser user = requireUser(username);
        user.setEnabled(false);
        user.setTokenVersion(user.getTokenVersion() + 1);
        repository.save(user);
    }

    private AppUser requireUser(String username) {
        return repository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Usuario no encontrado"));
    }

    private String normalizeUsername(String requested, String documentNumber) {
        String candidate = requested == null || requested.isBlank()
                ? documentNumber
                : requested;
        candidate = candidate == null ? "" : candidate.trim();
        if (!USERNAME.matcher(candidate).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El usuario debe tener entre 3 y 100 caracteres: letras, números, punto, guion o guion bajo");
        }
        return candidate;
    }
}
