package com.fredy.credits_service.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(
        name = "credit_installments",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_credit_installments_number",
                columnNames = {"credit_request_id", "installment_number"}))
public class CreditInstallment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "credit_request_id", nullable = false)
    private CreditRequest creditRequest;
    @Column(name = "installment_number", nullable = false)
    private Integer installmentNumber;
    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;
    @Column(name = "opening_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal openingBalance;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal principal;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal interest;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal total;
    @Column(name = "closing_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal closingBalance;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public CreditRequest getCreditRequest() { return creditRequest; }
    public void setCreditRequest(CreditRequest creditRequest) { this.creditRequest = creditRequest; }
    public Integer getInstallmentNumber() { return installmentNumber; }
    public void setInstallmentNumber(Integer installmentNumber) { this.installmentNumber = installmentNumber; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public BigDecimal getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; }
    public BigDecimal getPrincipal() { return principal; }
    public void setPrincipal(BigDecimal principal) { this.principal = principal; }
    public BigDecimal getInterest() { return interest; }
    public void setInterest(BigDecimal interest) { this.interest = interest; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public BigDecimal getClosingBalance() { return closingBalance; }
    public void setClosingBalance(BigDecimal closingBalance) { this.closingBalance = closingBalance; }
}
