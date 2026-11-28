package com.fredy.credits_service;

import com.fredy.credits_service.entity.CreditDocument;
import com.fredy.credits_service.entity.CreditDocumentType;
import com.fredy.credits_service.repository.CreditDocumentRepository;
import com.fredy.credits_service.repository.CreditRequestRepository;
import com.fredy.credits_service.service.CreditDocumentService;
import com.fredy.credits_service.service.CreditDocumentStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CreditDocumentServiceTest {
    @TempDir
    Path storagePath;

    private CreditDocumentRepository documentRepository;
    private CreditRequestRepository creditRepository;
    private CreditDocumentService service;

    @BeforeEach
    void setUp() {
        documentRepository = mock(CreditDocumentRepository.class);
        creditRepository = mock(CreditRequestRepository.class);
        service = new CreditDocumentService(
                documentRepository,
                creditRepository,
                new CreditDocumentStorage(storagePath.toString()));
        when(creditRepository.existsById(42L)).thenReturn(true);
        when(documentRepository.saveAndFlush(any(CreditDocument.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void storesDocumentUsingUuidAndDetectedMediaType() throws Exception {
        byte[] pdf = {0x25, 0x50, 0x44, 0x46, 0x2d, 0x31, 0x2e, 0x37};
        MockMultipartFile file = new MockMultipartFile(
                "file", "../income.pdf", "text/plain", pdf);

        CreditDocument saved = service.upload(
                42L, CreditDocumentType.INCOME_PROOF, file, "asesor");

        assertEquals("income.pdf", saved.getOriginalFilename());
        assertEquals("application/pdf", saved.getMediaType());
        assertEquals(pdf.length, saved.getSizeBytes());
        assertEquals("asesor", saved.getUploadedBy());
        assertArrayEquals(pdf, Files.readAllBytes(storagePath.resolve(saved.getId().toString())));
    }

    @Test
    void rejectsExtensionAndBinarySignatureMismatch() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "not-a-pdf.pdf", "application/pdf", "not a PDF".getBytes());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.upload(42L, CreditDocumentType.INCOME_PROOF, file, "asesor"));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void acceptsPngAndJpegSignaturesAndDerivesMediaTypes() {
        MockMultipartFile png = new MockMultipartFile(
                "file",
                "income.png",
                "application/octet-stream",
                new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a});
        MockMultipartFile jpg = new MockMultipartFile(
                "file", "income.jpg", "text/plain", new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff});
        MockMultipartFile jpeg = new MockMultipartFile(
                "file", "income.jpeg", "text/plain", new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff});

        assertEquals(
                "image/png",
                service.upload(42L, CreditDocumentType.INCOME_PROOF, png, "asesor").getMediaType());
        assertEquals(
                "image/jpeg",
                service.upload(42L, CreditDocumentType.INCOME_PROOF, jpg, "asesor").getMediaType());
        assertEquals(
                "image/jpeg",
                service.upload(42L, CreditDocumentType.INCOME_PROOF, jpeg, "asesor").getMediaType());
    }

    @Test
    void rejectsFilesOverFiveMebibytes() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large.pdf",
                "application/pdf",
                new byte[(int) CreditDocumentService.MAX_DOCUMENT_SIZE + 1]);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.upload(42L, CreditDocumentType.INCOME_PROOF, file, "asesor"));

        assertEquals(413, exception.getStatusCode().value());
    }

    @Test
    void acceptsFileAtTheFiveMebibyteLimit() {
        byte[] pdf = new byte[(int) CreditDocumentService.MAX_DOCUMENT_SIZE];
        pdf[0] = 0x25;
        pdf[1] = 0x50;
        pdf[2] = 0x44;
        pdf[3] = 0x46;
        pdf[4] = 0x2d;
        MockMultipartFile file = new MockMultipartFile(
                "file", "limit.pdf", "application/pdf", pdf);

        CreditDocument saved = service.upload(
                42L, CreditDocumentType.INCOME_PROOF, file, "asesor");

        assertEquals(CreditDocumentService.MAX_DOCUMENT_SIZE, saved.getSizeBytes());
    }

    @Test
    void listsAndDownloadsOnlyDocumentsBelongingToTheCredit() {
        UUID id = UUID.randomUUID();
        CreditDocument document = new CreditDocument();
        document.setId(id);
        document.setCreditId(42L);
        document.setOriginalFilename("income.pdf");
        document.setMediaType("application/pdf");
        byte[] pdf = {0x25, 0x50, 0x44, 0x46, 0x2d};
        new CreditDocumentStorage(storagePath.toString()).store(id, pdf);
        when(documentRepository.findAllByCreditIdOrderByUploadedAtDesc(42L))
                .thenReturn(List.of(document));
        when(documentRepository.findByIdAndCreditId(id, 42L)).thenReturn(Optional.of(document));

        assertEquals(id, service.list(42L).getFirst().getId());
        assertArrayEquals(pdf, service.download(42L, id).bytes());
        when(creditRepository.existsById(43L)).thenReturn(true);
        assertThrows(
                ResponseStatusException.class,
                () -> service.download(43L, id));
    }
}
