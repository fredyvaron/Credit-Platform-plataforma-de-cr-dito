package com.fredy.credits_service.service;

import com.fredy.credits_service.dto.CreditDocumentContent;
import com.fredy.credits_service.entity.CreditDocument;
import com.fredy.credits_service.entity.CreditDocumentType;
import com.fredy.credits_service.entity.CreditRequest;
import com.fredy.credits_service.repository.CreditDocumentRepository;
import com.fredy.credits_service.repository.CreditRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class CreditDocumentService {
    public static final long MAX_DOCUMENT_SIZE = 5L * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
    };

    private final CreditDocumentRepository documentRepository;
    private final CreditRequestRepository creditRepository;
    private final CreditDocumentStorage storage;

    public CreditDocumentService(
            CreditDocumentRepository documentRepository,
            CreditRequestRepository creditRepository,
            CreditDocumentStorage storage) {
        this.documentRepository = documentRepository;
        this.creditRepository = creditRepository;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public List<CreditDocument> list(Long creditId, String role, String officeCode) {
        requireCredit(creditId, role, officeCode);
        return documentRepository.findAllByCreditIdOrderByUploadedAtDesc(creditId);
    }

    @Transactional
    public CreditDocument upload(
            Long creditId,
            CreditDocumentType type,
            MultipartFile file,
            String username,
            String role,
            String officeCode) {
        requireCredit(creditId, role, officeCode);
        if (type == null || file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Seleccione un archivo válido");
        }
        if (file.getSize() > MAX_DOCUMENT_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "El archivo supera el límite de 5 MB");
        }

        String filename = safeFilename(file.getOriginalFilename());
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No fue posible leer el archivo recibido",
                    exception);
        }
        String mediaType = detectMediaType(filename, bytes);

        CreditDocument document = new CreditDocument();
        document.setId(UUID.randomUUID());
        document.setCreditId(creditId);
        document.setType(type);
        document.setOriginalFilename(filename);
        document.setMediaType(mediaType);
        document.setSizeBytes(bytes.length);
        document.setUploadedBy(username);
        document.setUploadedAt(Instant.now());

        storage.store(document.getId(), bytes);
        try {
            return documentRepository.saveAndFlush(document);
        } catch (RuntimeException exception) {
            try {
                storage.delete(document.getId());
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public CreditDocumentContent download(
            Long creditId, UUID documentId, String role, String officeCode) {
        requireCredit(creditId, role, officeCode);
        CreditDocument document = documentRepository.findByIdAndCreditId(documentId, creditId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Documento no encontrado"));
        return new CreditDocumentContent(
                document.getOriginalFilename(),
                document.getMediaType(),
                storage.read(documentId));
    }

    private void requireCredit(Long creditId, String role, String officeCode) {
        CreditRequest credit = creditRepository.findById(creditId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Solicitud no encontrada"));
        OfficeAccess.requireAccess(credit.getOfficeCode(), role, officeCode);
    }

    private String safeFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre del archivo es obligatorio");
        }
        String basename = originalFilename.replace('\\', '/');
        basename = basename.substring(basename.lastIndexOf('/') + 1);
        basename = basename.replaceAll("[\\p{Cntrl}]", "").trim();
        if (basename.isBlank() || basename.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre del archivo no es válido");
        }
        return basename;
    }

    private String detectMediaType(String filename, byte[] bytes) {
        if (bytes.length >= 5
                && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D'
                && bytes[3] == 'F' && bytes[4] == '-') {
            requireExtension(filename, "pdf");
            return "application/pdf";
        }
        if (startsWith(bytes, PNG_SIGNATURE)) {
            requireExtension(filename, "png");
            return "image/png";
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xff) == 0xff
                && (bytes[1] & 0xff) == 0xd8
                && (bytes[2] & 0xff) == 0xff) {
            String extension = extension(filename);
            if (!extension.equals("jpg") && !extension.equals("jpeg")) {
                throw invalidSignature();
            }
            return "image/jpeg";
        }
        throw invalidSignature();
    }

    private void requireExtension(String filename, String expected) {
        if (!extension(filename).equals(expected)) {
            throw invalidSignature();
        }
    }

    private String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private boolean startsWith(byte[] bytes, byte[] signature) {
        if (bytes.length < signature.length) {
            return false;
        }
        for (int index = 0; index < signature.length; index++) {
            if (bytes[index] != signature[index]) {
                return false;
            }
        }
        return true;
    }

    private ResponseStatusException invalidSignature() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "El contenido del archivo no coincide con una firma PDF, JPG, JPEG o PNG válida");
    }
}
