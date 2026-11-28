package com.fredy.credits_service.dto;

public record CreditDocumentContent(String originalFilename, String mediaType, byte[] bytes) {
}
