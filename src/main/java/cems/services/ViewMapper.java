package cems.services;

import cems.dto.Views.*;
import cems.models.*;
import cems.repositories.ProjectRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Entities to view records. Called inside the services' transactions. */
@Component
@RequiredArgsConstructor
class ViewMapper {
    private final ProjectRepo projectRepo;

    Ref ref(Employee e) {
        return new Ref(e.getId(), e.getName());
    }

    Person person(Employee e) {
        Department d = e.getDepartment();
        List<Ref> projects = e.getProjects().stream()
                .sorted(Comparator.comparing(Project::getTitle, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .map(p -> new Ref(p.getId(), p.getTitle())).toList();
        return new Person(e.getId(), e.getName(), e.getUsername(), e.getRole(),
                d == null ? null : new Ref(d.getId(), d.getDeptName()), projects, e.getLeaveBalance(), e.getPasswordHash() != null);
    }

    List<ProjectRow> projects(List<Project> list) {
        Map<Long, Long> people = projectRepo.countPeople().stream()
                .collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
        return list.stream().map(p -> new ProjectRow(p.getId(), p.getTitle(), p.getProgressPercent(),
                people.getOrDefault(p.getId(), 0L).intValue())).toList();
    }

    Leave leave(LeaveRequest l) {
        return new Leave(l.getId(), ref(l.getEmployee()), l.getType(), l.getStartDate(), l.getEndDate(), l.getDays(), l.getStatus());
    }

    Attendance attendance(AttendanceRecord a) {
        return new Attendance(a.getRecordId(), ref(a.getEmployee()), a.getDate(), a.getTimeIn(), a.getTimeOut(), a.getHoursWorked());
    }

    Today today(List<AttendanceRecord> forDay, Optional<AttendanceRecord> openBefore, LocalDate date) {
        if (forDay.isEmpty()) {
            return openBefore.map(o -> new Today(date, null, null, 0, o.getDate(), o.getTimeIn())).orElse(new Today(date, null, null, 0, null, null));
        }
        AttendanceRecord a = forDay.get(0);
        return new Today(date, a.getTimeIn(), a.getTimeOut(), a.getHoursWorked(), null, null);
    }

    Slip slip(SalarySlip s) {
        LocalDate issued = s.getIssuedOn();
        String period = issued != null
                ? issued.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + issued.getYear()
                : sentenceCase(s.getMonth());
        return new Slip(s.getId(), ref(s.getEmployee()), period, issued, s.getBasicPay(), s.getTax(), s.getNetPay());
    }

    private static String sentenceCase(String s) {
        return s == null || s.isEmpty() ? "" : s.charAt(0) + s.substring(1).toLowerCase(Locale.ENGLISH);
    }
}
