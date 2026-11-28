package com.fredy.offices_service.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "offices")
public class Office {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String address;

    @Column(length = 30)
    private String phone;

    @Column(nullable = false)
    private String municipality;

    @Column(nullable = false)
    private String department;

    @Column(name = "dane_code", nullable = false, length = 5)
    private String daneCode;

    @Column(name = "manager_name", nullable = false)
    private String managerName;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 20)
    private OfficeRiskLevel riskLevel;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getMunicipality() { return municipality; }
    public void setMunicipality(String municipality) { this.municipality = municipality; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getDaneCode() { return daneCode; }
    public void setDaneCode(String daneCode) { this.daneCode = daneCode; }
    public String getManagerName() { return managerName; }
    public void setManagerName(String managerName) { this.managerName = managerName; }
    public OfficeRiskLevel getRiskLevel() { return riskLevel; }
    public void setRiskLevel(OfficeRiskLevel riskLevel) { this.riskLevel = riskLevel; }
}
