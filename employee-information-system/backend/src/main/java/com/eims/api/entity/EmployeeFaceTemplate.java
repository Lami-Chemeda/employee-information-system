package com.eims.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "employee_face_template")
public class EmployeeFaceTemplate {
    @Id
    @Column(name = "employee_id", nullable = false)
    private Integer employeeId;

    @Column(name = "encrypted_descriptor", nullable = false, columnDefinition = "LONGBLOB")
    private byte[] encryptedDescriptor;

    @Column(name = "consent_at", nullable = false)
    private Instant consentAt;

    @Column(name = "enrolled_by", nullable = false, length = 23)
    private String enrolledBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "reset_locked_until")
    private Instant resetLockedUntil;

    public Integer getEmployeeId() { return employeeId; }
    public void setEmployeeId(Integer employeeId) { this.employeeId = employeeId; }
    public byte[] getEncryptedDescriptor() { return encryptedDescriptor; }
    public void setEncryptedDescriptor(byte[] encryptedDescriptor) { this.encryptedDescriptor = encryptedDescriptor; }
    public Instant getConsentAt() { return consentAt; }
    public void setConsentAt(Instant consentAt) { this.consentAt = consentAt; }
    public String getEnrolledBy() { return enrolledBy; }
    public void setEnrolledBy(String enrolledBy) { this.enrolledBy = enrolledBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public int getFailedAttempts() { return failedAttempts; }
    public void setFailedAttempts(int failedAttempts) { this.failedAttempts = failedAttempts; }
    public Instant getResetLockedUntil() { return resetLockedUntil; }
    public void setResetLockedUntil(Instant resetLockedUntil) { this.resetLockedUntil = resetLockedUntil; }
}
