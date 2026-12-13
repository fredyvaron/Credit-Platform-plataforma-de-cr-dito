package com.fredy.policies_service.service;

import com.fredy.policies_service.dto.PolicyVariableRequest;
import com.fredy.policies_service.entity.PolicyVariable;
import com.fredy.policies_service.entity.ReferenceAuditEvent;
import com.fredy.policies_service.repository.PolicyVariableRepository;
import com.fredy.policies_service.repository.ReferenceAuditRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Catálogo de variables de las reglas. Desde la interfaz solo se crean variables DERIVED (fórmula
 * aritmética sobre variables REQUEST o PROVIDER); los datos nuevos de origen requieren desarrollo.
 * Una variable usada por la política vigente no cambia su fórmula ni se desactiva: así una versión
 * de política siempre significa lo mismo.
 */
@Service
public class PolicyVariableService {

    static final String AUDIT_TYPE = "POLICY_VARIABLE";

    private final PolicyVariableRepository repository;
    private final ReferenceAuditRepository auditRepository;
    private final Clock clock;

    public PolicyVariableService(
            PolicyVariableRepository repository, ReferenceAuditRepository auditRepository, Clock clock) {
        this.repository = repository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    @Transactional
    public PolicyVariable create(PolicyVariableRequest request, String actor, String role) {
        RiskManagerAccess.require(role);
        if (repository.existsById(request.code())) {
            throw new IllegalArgumentException("Ya existe una variable con el código " + request.code());
        }
        Set<String> stages = stages(request.stages());
        String expression = validExpression(request.expression(), stages);
        PolicyVariable variable = new PolicyVariable(request.code(), request.label().trim(), PolicyVariable.NUMBER);
        variable.setSourceType(PolicyVariable.DERIVED);
        variable.setExpression(expression);
        variable.setStages(String.join(",", stages));
        variable.setDescription(trimToNull(request.description()));
        variable.setStatus("ACTIVE");
        touch(variable, actor);
        PolicyVariable saved = repository.saveAndFlush(variable);
        audit(saved.getCode(), "CREATED", actor, request.changeReason(), null, describe(saved));
        return saved;
    }

    @Transactional
    public PolicyVariable update(String code, PolicyVariableRequest request, String actor, String role) {
        RiskManagerAccess.require(role);
        PolicyVariable variable = find(code);
        if (!variable.getCode().equals(request.code())) {
            throw new IllegalArgumentException("El código de una variable no se puede cambiar");
        }
        String previous = describe(variable);
        boolean usedByActivePolicy = repository.countActiveRuleUsages(code) > 0;
        boolean derived = PolicyVariable.DERIVED.equals(variable.getSourceType());
        Set<String> stages = stages(request.stages());

        if (derived) {
            String expression = validExpression(request.expression(), stages);
            boolean formulaChanges = !expression.equals(variable.getExpression());
            boolean stagesShrink = !stages.containsAll(variable.stageList());
            if (usedByActivePolicy && (formulaChanges || stagesShrink)) {
                throw new IllegalStateException("La política vigente usa " + code
                        + ": no se puede cambiar su fórmula ni quitarle etapas. Cree una variable nueva"
                        + " y actualice las reglas, lo que genera una nueva revisión de la política.");
            }
            variable.setExpression(expression);
            variable.setStages(String.join(",", stages));
        } else {
            boolean sameStages = stages.equals(new LinkedHashSet<>(variable.stageList()));
            if (!sameStages || (request.expression() != null && !request.expression().isBlank())) {
                throw new IllegalArgumentException("Las variables de origen " + variable.getSourceType()
                        + " las define desarrollo: solo se edita su nombre, descripción y estado");
            }
        }
        String status = request.status() == null ? variable.getStatus() : request.status();
        if ("INACTIVE".equals(status) && variable.isActive()) {
            requireUnused(code, usedByActivePolicy);
        }
        variable.setStatus(status);
        variable.setLabel(request.label().trim());
        variable.setDescription(trimToNull(request.description()));
        touch(variable, actor);
        PolicyVariable saved = repository.saveAndFlush(variable);
        audit(code, "UPDATED", actor, request.changeReason(), previous, describe(saved));
        return saved;
    }

    /**
     * Borra una variable derivada que nunca se usó. Si alguna versión antigua la usó, se desactiva
     * para no romper la trazabilidad de esa versión. Devuelve null si se borró.
     */
    @Transactional
    public PolicyVariable delete(String code, String changeReason, String actor, String role) {
        RiskManagerAccess.require(role);
        if (changeReason == null || changeReason.isBlank()) {
            throw new IllegalArgumentException("El motivo es obligatorio");
        }
        PolicyVariable variable = find(code);
        if (!PolicyVariable.DERIVED.equals(variable.getSourceType())) {
            throw new IllegalArgumentException("Solo se eliminan variables derivadas; las demás se desactivan");
        }
        requireUnused(code, repository.countActiveRuleUsages(code) > 0);
        String previous = describe(variable);
        if (repository.countRuleUsages(code) > 0) {
            variable.setStatus("INACTIVE");
            touch(variable, actor);
            PolicyVariable saved = repository.saveAndFlush(variable);
            audit(code, "DEACTIVATED", actor, changeReason, previous, describe(saved));
            return saved;
        }
        repository.delete(variable);
        audit(code, "DELETED", actor, changeReason, previous, null);
        return null;
    }

    public List<ReferenceAuditEvent> history(String code) {
        return auditRepository.findByEntityTypeAndEntityKeyOrderByCreatedAtDescIdDesc(AUDIT_TYPE, code);
    }

    private void requireUnused(String code, boolean usedByActivePolicy) {
        if (usedByActivePolicy) {
            throw new IllegalStateException("La política vigente usa " + code
                    + ": quítela de las reglas antes de desactivarla o eliminarla");
        }
        List<String> dependents = repository.findAll().stream()
                .filter(other -> PolicyVariable.DERIVED.equals(other.getSourceType()) && other.isActive())
                .filter(other -> !other.getCode().equals(code))
                .filter(other -> ArithmeticExpression.parse(other.getExpression()).variables().contains(code))
                .map(PolicyVariable::getCode)
                .toList();
        if (!dependents.isEmpty()) {
            throw new IllegalStateException("Las variables " + dependents + " usan " + code + " en su fórmula");
        }
    }

    /**
     * La fórmula solo puede usar variables numéricas activas de origen REQUEST o PROVIDER (sin
     * encadenar derivadas, para evitar ciclos) que tengan valor en todas las etapas indicadas.
     */
    private String validExpression(String text, Set<String> stages) {
        ArithmeticExpression expression = ArithmeticExpression.parse(text);
        if (expression.variables().isEmpty()) {
            throw new IllegalArgumentException("La fórmula debe usar al menos una variable");
        }
        Map<String, PolicyVariable> catalog = repository.findAll().stream()
                .collect(Collectors.toMap(PolicyVariable::getCode, Function.identity()));
        for (String code : expression.variables()) {
            PolicyVariable used = catalog.get(code);
            if (used == null) {
                throw new IllegalArgumentException("La fórmula usa una variable desconocida: " + code);
            }
            if (PolicyVariable.DERIVED.equals(used.getSourceType())) {
                throw new IllegalArgumentException("La fórmula no puede usar otra variable derivada: " + code);
            }
            if (!PolicyVariable.NUMBER.equals(used.getDataType()) || !used.isActive()) {
                throw new IllegalArgumentException("La fórmula solo usa variables numéricas activas: " + code);
            }
            if (!used.stageList().containsAll(stages)) {
                throw new IllegalArgumentException(code + " no tiene valor en todas las etapas elegidas "
                        + stages + "; disponible en " + used.stageList());
            }
        }
        return text.trim();
    }

    private static Set<String> stages(List<String> requested) {
        // Orden fijo para que la columna y la auditoría sean comparables.
        Set<String> stages = new LinkedHashSet<>();
        PolicyVariable.ALL_STAGES.stream().filter(requested::contains).forEach(stages::add);
        if (stages.isEmpty()) {
            throw new IllegalArgumentException("Indique al menos una etapa");
        }
        return stages;
    }

    private PolicyVariable find(String code) {
        return repository.findById(code).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Variable no encontrada: " + code));
    }

    private void touch(PolicyVariable variable, String actor) {
        variable.setUpdatedBy(actor);
        variable.setUpdatedAt(Instant.now(clock));
    }

    private void audit(String code, String action, String actor, String reason, String previous, String next) {
        auditRepository.save(new ReferenceAuditEvent(
                AUDIT_TYPE, code, action, actor, reason.trim(), previous, next, Instant.now(clock)));
    }

    private static String describe(PolicyVariable variable) {
        return variable.getLabel() + "|" + variable.getSourceType() + "|" + variable.getStages() + "|"
                + variable.getStatus() + (variable.getExpression() == null ? "" : "|" + variable.getExpression());
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
