package com.eims.model;

import java.util.Set;

/**
 * Core role and status enumerations for the Employee Information System.
 */
public final class Enums {
    private Enums() {
    }

    public enum Role {
        ADMIN, HR, MANAGER, STAFF;

        public static Role parse(String raw) {
            if (raw == null) {
                throw new IllegalArgumentException("Role is required.");
            }
            return Role.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        }

        public boolean isOneOf(Role... allowed) {
            return Set.of(allowed).contains(this);
        }
    }

    public enum EmploymentStatus {
        ACTIVE, INACTIVE, ON_LEAVE, TERMINATED;

        public static EmploymentStatus parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return ACTIVE;
            }
            return EmploymentStatus.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        }
    }

    public enum ContractType {
        FULL_TIME, PART_TIME, CONTRACT, INTERN;

        public static ContractType parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return FULL_TIME;
            }
            return ContractType.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        }
    }

    public enum LeaveStatus {
        PENDING_MANAGER, PENDING_HR, APPROVED, REJECTED_MANAGER, REJECTED_HR, CANCELLED
    }

    public enum DocumentType {
        CONTRACT, ID_CARD, EDUCATIONAL_CERT, TRAINING_CERT, EXPERIENCE_LETTER, CERTIFICATE, TAX_FORM, OTHER;

        public static DocumentType parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return OTHER;
            }
            return DocumentType.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        }
    }
}
