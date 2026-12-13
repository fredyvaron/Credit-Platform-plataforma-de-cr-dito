package com.fredy.policies_service.entity;

import jakarta.persistence.*;

/** Catálogo de variables de las reglas. Las REQUEST y PROVIDER las carga Liquibase; las DERIVED se crean desde la interfaz. */
@Entity
@Table(name = "policy_variables")
public class PolicyVariable {
    public static final String NUMBER = "NUMBER";
    public static final String TEXT = "TEXT";
    public static final String REQUEST = "REQUEST";
    public static final String PROVIDER = "PROVIDER";
    public static final String DERIVED = "DERIVED";
    public static final java.util.List<String> ALL_STAGES = java.util.List.of("ANALYSIS", "APPROVAL", "DISBURSEMENT");

    @Id
    @Column(length = 40)
    private String code;

    @Column(nullable = false, length = 150)
    private String label;

    @Column(name = "data_type", nullable = false, length = 10)
    private String dataType;
    /** REQUEST (dato de la solicitud), PROVIDER (clase en risks-service) o DERIVED (fórmula). */
    @Column(name = "source_type", nullable = false, length = 20)
    private String sourceType = REQUEST;
    @Column(length = 1000)
    private String expression;
    /** Etapas separadas por coma en las que la variable tiene valor. */
    @Column(nullable = false, length = 100)
    private String stages = String.join(",", ALL_STAGES);
    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";
    @Column(length = 500)
    private String description;
    @Column(name = "updated_by", length = 100)
    private String updatedBy;
    @Column(name = "updated_at")
    private java.time.Instant updatedAt;

    protected PolicyVariable() {
    }

    public PolicyVariable(String code, String label, String dataType) {
        this.code = code;
        this.label = label;
        this.dataType = dataType;
    }

    public String getCode() { return code; }
    public String getLabel() { return label; }
    public String getDataType() { return dataType; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getExpression() { return expression; }
    public void setExpression(String expression) { this.expression = expression; }
    public String getStages() { return stages; }
    public void setStages(String stages) { this.stages = stages; }
    public java.util.List<String> stageList() { return java.util.List.of(stages.split(",")); }
    public boolean availableIn(String stage) { return stageList().contains(stage); }
    public boolean isActive() { return "ACTIVE".equals(status); }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public void setLabel(String label) { this.label = label; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public java.time.Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(java.time.Instant updatedAt) { this.updatedAt = updatedAt; }
}
