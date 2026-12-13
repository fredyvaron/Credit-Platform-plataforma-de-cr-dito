package com.fredy.credits_service.controller;

import com.fredy.credits_service.client.RiskEvaluationDetail;
import com.fredy.credits_service.dto.ApproveCreditRequest;
import com.fredy.credits_service.dto.CorrectCreditRequest;
import com.fredy.credits_service.dto.CoDebtorRequest;
import com.fredy.credits_service.dto.ComplianceReviewRequest;
import com.fredy.credits_service.dto.CreateCreditRequest;
import com.fredy.credits_service.dto.CreditDocumentContent;
import com.fredy.credits_service.dto.CreditDocumentResponse;
import com.fredy.credits_service.dto.CreditResponse;
import com.fredy.credits_service.dto.DisbursementRequest;
import com.fredy.credits_service.dto.RejectCreditRequest;
import com.fredy.credits_service.entity.CreditDocumentType;
import com.fredy.credits_service.service.CreditDocumentService;
import com.fredy.credits_service.service.CreditRequestService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/credits")
public class CreditRequestController {
    private final CreditRequestService service;
    private final CreditDocumentService documentService;

    public CreditRequestController(CreditRequestService service, CreditDocumentService documentService) {
        this.service = service;
        this.documentService = documentService;
    }

    @GetMapping
    public List<CreditResponse> getAll(@AuthenticationPrincipal Jwt jwt) {
        return service.findAll(jwt.getClaimAsString("role"), jwt.getClaimAsString("officeCode"))
                .stream().map(CreditResponse::from).toList();
    }

    @GetMapping("/{id}")
    public CreditResponse getOne(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return CreditResponse.detail(service.findDetail(
                id, jwt.getClaimAsString("role"), jwt.getClaimAsString("officeCode")));
    }

    @PostMapping
    public CreditResponse create(
            @Valid @RequestBody CreateCreditRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @AuthenticationPrincipal Jwt jwt) {
        return CreditResponse.from(service.create(
                request,
                jwt.getSubject(),
                jwt.getClaimAsString("role"),
                jwt.getClaimAsString("officeCode"),
                idempotencyKey));
    }

    @PostMapping("/{id}/approve")
    public CreditResponse approve(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody(required = false) ApproveCreditRequest request) {
        return CreditResponse.from(service.approve(
                id,
                jwt.getSubject(),
                jwt.getClaimAsString("role"),
                jwt.getClaimAsString("officeCode"),
                request == null ? null : request.reason()));
    }

    @PostMapping("/{id}/retry-risk")
    public CreditResponse retryRisk(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {
        return CreditResponse.from(service.retryRiskEvaluation(
                id, jwt.getSubject(), jwt.getClaimAsString("role"), jwt.getClaimAsString("officeCode")));
    }

    @PostMapping("/{id}/resubmit-risk")
    public CreditResponse resubmitAfterCorrection(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CorrectCreditRequest request) {
        return CreditResponse.from(service.resubmitAfterCorrection(
                id, request, jwt.getSubject(), jwt.getClaimAsString("role"), jwt.getClaimAsString("officeCode")));
    }

    @GetMapping("/{id}/stage-evaluations")
    public java.util.List<com.fredy.credits_service.client.StageEvaluationResult> stageEvaluations(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.stageEvaluations(
                id, jwt.getClaimAsString("role"), jwt.getClaimAsString("officeCode"));
    }

    @GetMapping("/{id}/risk-evaluation")
    public RiskEvaluationDetail riskEvaluation(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.riskEvaluationDetail(
                id, jwt.getClaimAsString("role"), jwt.getClaimAsString("officeCode"));
    }

    @PostMapping("/{id}/co-debtor")
    public CreditResponse addCoDebtor(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CoDebtorRequest request) {
        return CreditResponse.from(service.addCoDebtor(
                id, request, jwt.getSubject(), jwt.getClaimAsString("role")));
    }

    @PostMapping("/{id}/compliance-review")
    public CreditResponse reviewCompliance(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ComplianceReviewRequest request) {
        return CreditResponse.from(service.reviewCompliance(
                id, request, jwt.getSubject(), jwt.getClaimAsString("role")));
    }

    @PostMapping("/{id}/reject")
    public CreditResponse reject(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody RejectCreditRequest request) {
        return CreditResponse.from(service.reject(
                id,
                jwt.getSubject(),
                jwt.getClaimAsString("role"),
                jwt.getClaimAsString("officeCode"),
                request.reason()));
    }

    @PostMapping("/{id}/disburse")
    public CreditResponse disburse(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody(required = false) DisbursementRequest request) {
        return CreditResponse.from(service.disburse(
                id,
                request,
                jwt.getSubject(),
                jwt.getClaimAsString("role"),
                jwt.getClaimAsString("officeCode")));
    }

    @GetMapping("/{id}/documents")
    public List<CreditDocumentResponse> documents(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return documentService.list(id, jwt.getClaimAsString("role"), jwt.getClaimAsString("officeCode"))
                .stream().map(CreditDocumentResponse::from).toList();
    }

    @PostMapping(value = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CreditDocumentResponse uploadDocument(
            @PathVariable Long id,
            @RequestParam("type") CreditDocumentType type,
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) {
        return CreditDocumentResponse.from(
                documentService.upload(
                        id,
                        type,
                        file,
                        jwt.getSubject(),
                        jwt.getClaimAsString("role"),
                        jwt.getClaimAsString("officeCode")));
    }

    @GetMapping("/{id}/documents/{documentId}")
    public ResponseEntity<byte[]> downloadDocument(
            @PathVariable Long id,
            @PathVariable UUID documentId,
            @AuthenticationPrincipal Jwt jwt) {
        CreditDocumentContent content = documentService.download(
                id, documentId, jwt.getClaimAsString("role"), jwt.getClaimAsString("officeCode"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.mediaType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(content.originalFilename(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(content.bytes());
    }
}
