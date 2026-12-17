package cems.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@DiscriminatorValue("EMPLOYEE")
@Getter
@Setter
public class Employee extends User {
    private String phone;
    private int leaveBalance = 20;

    @ManyToOne(fetch = FetchType.LAZY)
    private Department department;

    @ManyToMany
    private List<Project> projects = new ArrayList<>();

    @OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LeaveRequest> leaveRequests = new ArrayList<>();

    @OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AttendanceRecord> attendanceRecords = new ArrayList<>();

    @OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SalarySlip> salarySlips = new ArrayList<>();

    @Override
    public Role getRole() {
        return Role.EMPLOYEE;
    }

    // GRASP CREATOR: the employee owns its leave requests, so it creates them and pays for them.
    public LeaveRequest createLeaveRequest(String reason, LocalDate startDate, LocalDate endDate) {
        LeaveRequest req = new LeaveRequest();
        req.setEmployee(this);
        req.setType(reason);
        req.setStartDate(startDate);
        req.setEndDate(endDate);
        leaveBalance -= req.getDays();
        return req;
    }

    /** Gives the days of a rejected request back. */
    public void refundLeave(int days) {
        leaveBalance += days;
    }

    public boolean isAssignedTo(Long projectId) {
        return projects.stream().anyMatch(p -> p.getId().equals(projectId));
    }
}
