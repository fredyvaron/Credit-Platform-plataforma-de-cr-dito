package com.fredy.credits_service.dto;

import com.fredy.credits_service.entity.CreditDocument;
import com.fredy.credits_service.entity.CreditDocumentType;

import java.time.Instant;
import java.util.UUID;

public record CreditDocumentResponse(
        UUID id,
        CreditDocumentType type,
        String originalFilename,
        String mediaType,
        long sizeBytes,
        String uploadedBy,
        Instant uploadedAt) {

    public static CreditDocumentResponse from(CreditDocument document) {
        return new CreditDocumentResponse(
                document.getId(),
                document.getType(),
                document.getOriginalFilename(),
                document.getMediaType(),
                document.getSizeBytes(),
                document.getUploadedBy(),
                document.getUploadedAt());
    }
}
