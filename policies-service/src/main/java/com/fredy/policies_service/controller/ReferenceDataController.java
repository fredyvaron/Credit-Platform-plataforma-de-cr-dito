package com.fredy.policies_service.controller;

import com.fredy.policies_service.dto.ChangeReasonRequest;
import com.fredy.policies_service.dto.MinimumWageRequest;
import com.fredy.policies_service.dto.MinimumWageResponse;
import com.fredy.policies_service.dto.ReferenceAuditResponse;
import com.fredy.policies_service.dto.RiskGroupResponse;
import com.fredy.policies_service.dto.PolicyVariableRequest;
import com.fredy.policies_service.dto.PolicyVariableResponse;
import com.fredy.policies_service.dto.RiskGroupsUpdateRequest;
import com.fredy.policies_service.service.MinimumWageService;
import com.fredy.policies_service.service.PolicyVariableService;
import com.fredy.policies_service.service.RiskGroupService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/policies")
public class ReferenceDataController {
    private final MinimumWageService minimumWages;
    private final RiskGroupService riskGroups;
    private final PolicyVariableService variables;

    public ReferenceDataController(
            MinimumWageService minimumWages, RiskGroupService riskGroups, PolicyVariableService variables) {
        this.variables = variables;
        this.minimumWages = minimumWages;
        this.riskGroups = riskGroups;
    }

    @GetMapping("/minimum-wages")
    public List<MinimumWageResponse> minimumWages() {
        return minimumWages.findAll().stream().map(MinimumWageResponse::from).toList();
    }

    @PostMapping("/minimum-wages")
    public MinimumWageResponse createMinimumWage(
            @Valid @RequestBody MinimumWageRequest request, Authentication authentication) {
        return MinimumWageResponse.from(
                minimumWages.create(request, authentication.getName(), role(authentication)));
    }

    @PutMapping("/minimum-wages/{year}")
    public MinimumWageResponse updateMinimumWage(
            @PathVariable int year,
            @Valid @RequestBody MinimumWageRequest request,
            Authentication authentication) {
        return MinimumWageResponse.from(
                minimumWages.update(year, request, authentication.getName(), role(authentication)));
    }

    @GetMapping("/minimum-wages/{year}/audit")
    public List<ReferenceAuditResponse> minimumWageAudit(@PathVariable int year) {
        return minimumWages.audit(year).stream().map(ReferenceAuditResponse::from).toList();
    }

    @PostMapping("/variables")
    public PolicyVariableResponse createVariable(
            @Valid @RequestBody PolicyVariableRequest request, Authentication authentication) {
        return PolicyVariableResponse.from(
                variables.create(request, authentication.getName(), role(authentication)));
    }

    @PutMapping("/variables/{code}")
    public PolicyVariableResponse updateVariable(
            @PathVariable String code,
            @Valid @RequestBody PolicyVariableRequest request,
            Authentication authentication) {
        return PolicyVariableResponse.from(
                variables.update(code, request, authentication.getName(), role(authentication)));
    }

    /** 204 si se borró; 200 con la variable si se desactivó porque una versión antigua la usó. */
    @DeleteMapping("/variables/{code}")
    public ResponseEntity<PolicyVariableResponse> deleteVariable(
            @PathVariable String code,
            @Valid @RequestBody ChangeReasonRequest request,
            Authentication authentication) {
        var deactivated = variables.delete(code, request.changeReason(), authentication.getName(), role(authentication));
        return deactivated == null
                ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(PolicyVariableResponse.from(deactivated));
    }

    @GetMapping("/variables/{code}/audit")
    public List<ReferenceAuditResponse> variableAudit(@PathVariable String code) {
        return variables.history(code).stream().map(ReferenceAuditResponse::from).toList();
    }

    @GetMapping("/risk-groups")
    public List<RiskGroupResponse> riskGroups() {
        return riskGroups.findAll().stream().map(RiskGroupResponse::from).toList();
    }

    @PutMapping("/risk-groups")
    public List<RiskGroupResponse> replaceRiskGroups(
            @Valid @RequestBody RiskGroupsUpdateRequest request, Authentication authentication) {
        return riskGroups.replaceAll(request, authentication.getName(), role(authentication))
                .stream().map(RiskGroupResponse::from).toList();
    }

    @GetMapping("/risk-groups/audit")
    public List<ReferenceAuditResponse> riskGroupAudit() {
        return riskGroups.audit().stream().map(ReferenceAuditResponse::from).toList();
    }

    private String role(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> !authority.startsWith("FACTOR_"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("El token no contiene un rol"));
    }
}
