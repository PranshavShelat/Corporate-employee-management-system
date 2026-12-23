package cems.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Getter
@Setter
public class AttendanceRecord {
    /** Clock out ends an open shift that started less than this long ago, whatever the date, such as a night shift. */
    public static final java.time.Duration CLOCK_OUT_WINDOW = java.time.Duration.ofHours(16);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long recordId;
    private LocalDate date;
    private LocalTime timeIn;
    private LocalTime timeOut;
    private float hoursWorked;

    @ManyToOne(fetch = FetchType.LAZY)
    private Employee employee;

    // GRASP INFORMATION EXPERT: the record holds both times, so it works out the hours.
    public void calculateHours() {
        if (timeIn != null && timeOut != null) {
            this.hoursWorked = Duration.between(timeIn, timeOut).toMinutes() / 60.0f;
        }
    }

    /** Ends the shift at this moment, which may be on a later day than it started; the hours run across midnight. */
    public void close(LocalDateTime at) {
        LocalDateTime start = date.atTime(timeIn);
        if (at.isBefore(start)) throw new IllegalArgumentException("A shift can't end before it starts");
        this.timeOut = at.toLocalTime();
        this.hoursWorked = Duration.between(start, at).toMinutes() / 60.0f;
    }
}
