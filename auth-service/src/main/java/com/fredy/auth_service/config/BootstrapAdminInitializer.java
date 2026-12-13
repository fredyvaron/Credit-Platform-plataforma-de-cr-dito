package com.fredy.auth_service.config;

import com.fredy.auth_service.entity.AppUser;
import com.fredy.auth_service.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Crea el primer administrador de RR.HH. solo si se configuran sus credenciales
 * y aún no existe ningún usuario con ese rol. No imprime secretos.
 */
@Component
public class BootstrapAdminInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public BootstrapAdminInitializer(
            AppUserRepository repository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin.username:}") String username,
            @Value("${app.bootstrap.admin.password:}") String password) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() || password.isBlank()) {
            return;
        }
        if (repository.existsByRole("ADMINISTRADOR_RRHH")) {
            return;
        }
        if (repository.existsByUsername(username.trim())) {
            log.warn("No se creó el administrador inicial: el usuario ya existe");
            return;
        }
        AppUser admin = new AppUser();
        admin.setUsername(username.trim());
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole("ADMINISTRADOR_RRHH");
        admin.setEnabled(true);
        admin.setMustChangePassword(true);
        repository.save(admin);
        log.info("Administrador inicial de RR.HH. creado; debe cambiar la contraseña al ingresar");
    }
}
