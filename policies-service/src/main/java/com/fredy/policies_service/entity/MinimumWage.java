package com.fredy.policies_service.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "minimum_wages")
public class MinimumWage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "valid_year", nullable = false, unique = true)
    private Integer validYear;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "base_salary", nullable = false, precision = 15, scale = 2)
    private BigDecimal baseSalary;

    @Column(name = "salary_with_transport", nullable = false, precision = 15, scale = 2)
    private BigDecimal salaryWithTransport;

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "updated_at")
    private Instant updatedAt;

    public Long getId() { return id; }
    public Integer getValidYear() { return validYear; }
    public void setValidYear(Integer validYear) { this.validYear = validYear; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getBaseSalary() { return baseSalary; }
    public void setBaseSalary(BigDecimal baseSalary) { this.baseSalary = baseSalary; }
    public BigDecimal getSalaryWithTransport() { return salaryWithTransport; }
    public void setSalaryWithTransport(BigDecimal salaryWithTransport) { this.salaryWithTransport = salaryWithTransport; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public String describe() {
        return "status=" + status + ";baseSalary=" + baseSalary.toPlainString()
                + ";salaryWithTransport=" + salaryWithTransport.toPlainString();
    }
}
