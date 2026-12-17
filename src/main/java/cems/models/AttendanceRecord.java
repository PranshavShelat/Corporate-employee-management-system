package cems.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Getter
@Setter
public class AttendanceRecord {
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
}
