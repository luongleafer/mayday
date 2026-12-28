package mayday.entities.hosobenhan;

import jakarta.persistence.EnumeratedValue;

public enum TrangThaiBenhAnType {
    DRAFT("draft"),
    PENDING("pending"),
    IN_PROGRESS("in-progress"),
    COMPLETED("completed"),
    CANCELLED("cancelled");

    @EnumeratedValue
    final String value;

    TrangThaiBenhAnType(String value) {
        this.value = value;
    }

    @Override
    public String toString() {
        return value;
    }
}
