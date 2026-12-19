package cems.models;

import jakarta.persistence.AttributeConverter;

public enum LeaveStatus {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    /** Withdrawn by the person while it was pending. */
    CANCELLED("Cancelled"),
    /** An unrecognised value left by an older version, which stored whatever the request sent. */
    UNKNOWN("Unknown");

    private final String label;

    LeaveStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Stored as plain text, as before. Reading never fails on old data. */
    @jakarta.persistence.Converter
    public static class Converter implements AttributeConverter<LeaveStatus, String> {
        @Override
        public String convertToDatabaseColumn(LeaveStatus status) {
            return status == null ? null : status.name();
        }

        @Override
        public LeaveStatus convertToEntityAttribute(String value) {
            for (LeaveStatus s : values()) {
                if (s.name().equals(value)) return s;
            }
            return UNKNOWN;
        }
    }
}
