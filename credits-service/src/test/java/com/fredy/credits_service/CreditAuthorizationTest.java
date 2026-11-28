package com.fredy.credits_service;

import com.fredy.credits_service.config.SecurityConfig;
import com.fredy.credits_service.controller.CreditRequestController;
import com.fredy.credits_service.dto.CoDebtorRequest;
import com.fredy.credits_service.dto.ComplianceReviewRequest;
import com.fredy.credits_service.dto.CreateCreditRequest;
import com.fredy.credits_service.dto.DisbursementRequest;
import com.fredy.credits_service.entity.CreditDocument;
import com.fredy.credits_service.entity.CreditRequest;
import com.fredy.credits_service.service.CreditDocumentService;
import com.fredy.credits_service.service.CreditRequestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CreditRequestController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-with-at-least-thirty-two-bytes",
        "app.jwt.issuer=auth-service"
})
class CreditAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CreditRequestService service;

    @MockitoBean
    private CreditDocumentService documentService;

    @Test
    void authenticatedUserCanReadCreditDetail() throws Exception {
        when(service.findDetail(1L)).thenReturn(new CreditRequest());

        mockMvc.perform(get("/api/credits/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("CAJERO"))))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsCreditDetailWithoutToken() throws Exception {
        mockMvc.perform(get("/api/credits/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void documentListingRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/credits/1/documents"))
                .andExpect(status().isUnauthorized());

        when(documentService.list(1L)).thenReturn(java.util.List.of());
        mockMvc.perform(get("/api/credits/1/documents")
                        .with(jwt().authorities(new SimpleGrantedAuthority("AUDITOR"))))
                .andExpect(status().isOk());
    }

    @Test
    void authenticatedUserCanUploadIncomeDocument() throws Exception {
        CreditDocument document = new CreditDocument();
        document.setId(java.util.UUID.randomUUID());
        document.setCreditId(1L);
        document.setType(com.fredy.credits_service.entity.CreditDocumentType.INCOME_PROOF);
        document.setOriginalFilename("income.pdf");
        document.setMediaType("application/pdf");
        document.setSizeBytes(8);
        document.setUploadedBy("user");
        document.setUploadedAt(java.time.Instant.now());
        when(documentService.upload(
                eq(1L),
                eq(com.fredy.credits_service.entity.CreditDocumentType.INCOME_PROOF),
                any(),
                anyString())).thenReturn(document);
        MockMultipartFile file = new MockMultipartFile(
                "file", "income.pdf", "application/pdf", new byte[] {1, 2, 3});

        mockMvc.perform(multipart("/api/credits/1/documents")
                        .file(file)
                        .param("type", "INCOME_PROOF")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsCreateWithoutToken() throws Exception {
        mockMvc.perform(post("/api/credits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCredit()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonSalesUserCannotCreate() throws Exception {
        mockMvc.perform(post("/api/credits")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ANALISTA_CREDITO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCredit()))
                .andExpect(status().isForbidden());
    }

    @Test
    void salesUserCanCreate() throws Exception {
        when(service.create(any(CreateCreditRequest.class), anyString()))
                .thenReturn(new CreditRequest());

        mockMvc.perform(post("/api/credits")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCredit()))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsInvalidCreditPayload() throws Exception {
        mockMvc.perform(post("/api/credits")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void salesUserCannotApprove() throws Exception {
        mockMvc.perform(post("/api/credits/1/approve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void creditAnalystCannotApprove() throws Exception {
        mockMvc.perform(post("/api/credits/1/approve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ANALISTA_CREDITO"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void branchManagerCanApprove() throws Exception {
        when(service.approve(eq(1L), any(), any(), any(), any())).thenReturn(new CreditRequest());

        mockMvc.perform(post("/api/credits/1/approve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_SUCURSAL"))))
                .andExpect(status().isOk());
    }

    @Test
    void riskManagerCanApproveWithReason() throws Exception {
        when(service.approve(eq(1L), any(), any(), any(), any())).thenReturn(new CreditRequest());

        mockMvc.perform(post("/api/credits/1/approve")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_RIESGO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Excepcion aprobada\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void salesUserCanRetryRisk() throws Exception {
        when(service.retryRiskEvaluation(eq(1L), any(), any())).thenReturn(new CreditRequest());

        mockMvc.perform(post("/api/credits/1/retry-risk")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL"))))
                .andExpect(status().isOk());
    }

    @Test
    void salesUserCanRegisterCoDebtor() throws Exception {
        when(service.addCoDebtor(eq(1L), any(CoDebtorRequest.class), anyString(), any()))
                .thenReturn(new CreditRequest());

        mockMvc.perform(post("/api/credits/1/co-debtor")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ASESOR_COMERCIAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Codeudor Demo","documentNumber":"CC-2",
                                 "monthlyIncome":2000000,"otherMonthlyObligations":0,
                                 "incomeProofReference":"soportes/codeudor.pdf",
                                 "consent":true,"pep":false,"foreignTaxResident":false}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void complianceOfficerCanReviewCompliance() throws Exception {
        when(service.reviewCompliance(eq(1L), any(ComplianceReviewRequest.class), anyString(), any()))
                .thenReturn(new CreditRequest());

        mockMvc.perform(post("/api/credits/1/compliance-review")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("OFICIAL_CUMPLIMIENTO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void branchManagerCannotReviewCompliance() throws Exception {
        mockMvc.perform(post("/api/credits/1/compliance-review")
                        .with(jwt().authorities(new SimpleGrantedAuthority("GERENTE_SUCURSAL")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cashierCannotReject() throws Exception {
        mockMvc.perform(post("/api/credits/1/reject")
                        .with(jwt().authorities(new SimpleGrantedAuthority("CAJERO"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void analystCanRejectWithRequiredReason() throws Exception {
        CreditRequest result = new CreditRequest();
        result.setId(1L);
        when(service.reject(
                eq(1L),
                anyString(),
                anyString(),
                nullable(String.class),
                anyString()))
                .thenReturn(result);

        mockMvc.perform(post("/api/credits/1/reject")
                        .with(jwt().jwt(jwt -> jwt.subject("analista")
                                .claim("role", "ANALISTA_CREDITO"))
                                .authorities(new SimpleGrantedAuthority("ANALISTA_CREDITO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Documentación incompleta\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsRequestWithoutRejectionReason() throws Exception {
        mockMvc.perform(post("/api/credits/1/reject")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ANALISTA_CREDITO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cashierCanDisburse() throws Exception {
        CreditRequest result = new CreditRequest();
        result.setId(1L);
        when(service.disburse(
                anyLong(),
                any(DisbursementRequest.class),
                anyString(),
                nullable(String.class),
                nullable(String.class)))
                .thenReturn(result);

        mockMvc.perform(post("/api/credits/1/disburse")
                        .with(jwt().authorities(new SimpleGrantedAuthority("CAJERO")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    private String validCredit() {
        return """
                {"clientId":1,"requestedAmount":4000,"termMonths":12,
                 "monthlyIncome":2000000,"otherMonthlyObligations":0,
                 "incomeProofReference":"soportes/ingreso.pdf",
                 "pep":false,"foreignTaxResident":false}
                """;
    }
}
