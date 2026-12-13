package com.fredy.policies_service.controller;

import com.fredy.policies_service.dto.ActivePolicyRulesResponse;
import com.fredy.policies_service.dto.ApprovalRuleDecision;
import com.fredy.policies_service.dto.ApprovalRuleLookupRequest;
import com.fredy.policies_service.dto.PolicyAuditResponse;
import com.fredy.policies_service.dto.PolicyRequest;
import com.fredy.policies_service.dto.PolicyResponse;
import com.fredy.policies_service.dto.PolicyVariableResponse;
import com.fredy.policies_service.service.RiskPolicyService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/policies")
public class RiskPolicyController {
    private final RiskPolicyService service;

    public RiskPolicyController(RiskPolicyService service) { this.service = service; }

    @GetMapping("/current")
    public PolicyResponse getCurrent() {
        return PolicyResponse.from(service.getCurrent());
    }

    @GetMapping("/current/audit")
    public List<PolicyAuditResponse> getCurrentAudit() {
        return service.auditCurrent().stream().map(PolicyAuditResponse::from).toList();
    }

    @PutMapping("/current")
    public PolicyResponse saveCurrent(
            @Valid @RequestBody PolicyRequest request,
            Authentication authentication) {
        return PolicyResponse.from(
                service.saveCurrent(request, authentication.getName(), role(authentication)));
    }

    @GetMapping("/active")
    public PolicyResponse getActive() {
        return PolicyResponse.from(service.getCurrent());
    }

    @GetMapping("/active/rules")
    public ActivePolicyRulesResponse getActiveRules() {
        return service.activeRules();
    }

    @GetMapping("/variables")
    public List<PolicyVariableResponse> variables() {
        return service.variables().stream().map(PolicyVariableResponse::from).toList();
    }

    @PostMapping("/approval-rule")
    public ApprovalRuleDecision resolveApprovalRule(
            @Valid @RequestBody ApprovalRuleLookupRequest request) {
        return service.resolveApprovalRule(request);
    }

    private String role(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> !authority.startsWith("FACTOR_"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("El token no contiene un rol"));
    }
}
