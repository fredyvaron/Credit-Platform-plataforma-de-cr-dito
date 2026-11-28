package com.fredy.credits_service.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import java.util.UUID;

@Service
public class CreditDocumentStorage {
    private final Path root;

    public CreditDocumentStorage(
            @Value("${app.documents.storage-path:/var/lib/credit-documents}") String storagePath) {
        root = Path.of(storagePath).toAbsolutePath().normalize();
    }

    public void store(UUID id, byte[] bytes) {
        Path destination = root.resolve(id.toString()).normalize();
        if (!destination.getParent().equals(root)) {
            throw new IllegalStateException("Ruta de almacenamiento de documentos inválida");
        }
        boolean created = false;
        try {
            Files.createDirectories(root);
            Files.setPosixFilePermissions(
                    root,
                    Set.of(
                            PosixFilePermission.OWNER_READ,
                            PosixFilePermission.OWNER_WRITE,
                            PosixFilePermission.OWNER_EXECUTE));
            Files.createFile(
                    destination,
                    PosixFilePermissions.asFileAttribute(
                            Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)));
            created = true;
            Files.write(destination, bytes, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            if (created) {
                try {
                    Files.deleteIfExists(destination);
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "No fue posible almacenar el documento",
                    exception);
        } catch (UnsupportedOperationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "El almacenamiento de documentos debe soportar permisos privados del sistema de archivos",
                    exception);
        }
    }

    public byte[] read(UUID id) {
        try {
            return Files.readAllBytes(root.resolve(id.toString()));
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "No fue posible leer el documento almacenado",
                    exception);
        }
    }

    public void delete(UUID id) throws IOException {
        Files.deleteIfExists(root.resolve(id.toString()));
    }
}
