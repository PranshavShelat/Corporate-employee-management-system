package cems.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Entity
@Getter
@Setter
public class LeaveRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String type;
    private LocalDate startDate;
    private LocalDate endDate;

    @Setter(lombok.AccessLevel.NONE)
    @Convert(converter = LeaveStatus.Converter.class)
    private LeaveStatus status = LeaveStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    private Employee employee;

    /** Calendar days covered, counting both ends. */
    public int getDays() {
        return Math.toIntExact(ChronoUnit.DAYS.between(startDate, endDate) + 1);
    }

    public boolean overlaps(LocalDate from, LocalDate to) {
        return !from.isAfter(endDate) && !to.isBefore(startDate);
    }

    public void approve() {
        requirePending();
        status = LeaveStatus.APPROVED;
    }

    /** Rejects the request and returns its days to the employee, once. */
    public void reject() {
        requirePending();
        status = LeaveStatus.REJECTED;
        employee.refundLeave(getDays());
    }

    private void requirePending() {
        if (status != LeaveStatus.PENDING) {
            throw new IllegalStateException("This request has already been decided.");
        }
    }
}
