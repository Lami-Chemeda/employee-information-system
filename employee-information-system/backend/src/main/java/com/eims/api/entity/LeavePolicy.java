package com.eims.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "leave_type_policy")
public class LeavePolicy {
    @Id
    @Column(nullable = false, length = 32)
    private String code;

    @Column(name = "display_name", nullable = false, length = 60)
    private String displayName;

    @Column(name = "annual_quota", nullable = false)
    private int annualQuota;

    @Column(name = "carry_forward_max", nullable = false)
    private int carryForwardMax = 5;

    @Column(nullable = false)
    private boolean paid = true;

    @Column(name = "requires_document", nullable = false)
    private boolean requiresDocument = false;

    @Column(nullable = false)
    private boolean active = true;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public int getAnnualQuota() { return annualQuota; }
    public void setAnnualQuota(int annualQuota) { this.annualQuota = annualQuota; }
    public int getCarryForwardMax() { return carryForwardMax; }
    public void setCarryForwardMax(int carryForwardMax) { this.carryForwardMax = carryForwardMax; }
    public boolean isPaid() { return paid; }
    public void setPaid(boolean paid) { this.paid = paid; }
    public boolean isRequiresDocument() { return requiresDocument; }
    public void setRequiresDocument(boolean requiresDocument) { this.requiresDocument = requiresDocument; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
