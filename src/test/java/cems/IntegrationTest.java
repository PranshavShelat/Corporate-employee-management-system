package cems;

import cems.models.*;
import cems.patterns.UserFactory;
import cems.repositories.*;
import cems.security.CemsUser;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

/**
 * The whole app on an empty in-memory database, refilled before each test:
 * Engineering has Vikram (manager) and Asha; Design has Meera (manager) and Rohan. Asha is on Payments, Rohan on Branding.
 */
@SpringBootTest(properties = {"cems.admin.username=", "cems.admin.password="})
@AutoConfigureMockMvc
@Import(TestDatabase.class)
abstract class IntegrationTest {
    static final String PASSWORD = "correct-horse";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired UserFactory factory;
    @Autowired UserRepo users;
    @Autowired AdministratorRepo administrators;
    @Autowired EmployeeRepo employees;
    @Autowired DepartmentRepo departments;
    @Autowired ProjectRepo projects;
    @Autowired cems.security.LoginAttempts loginAttempts;
    @Autowired LeaveRepo leaves;
    @Autowired AttendanceRepo attendance;
    @Autowired SalarySlipRepo slips;

    User admin;
    Employee asha, rohan, vikram, meera;
    Department engineering, design;
    Project payments, branding;

    @BeforeEach
    void fill() {
        loginAttempts.clear();
        loginAttempts.setClock(java.time.Clock.systemUTC());
        for (String table : new String[]{"leave_request", "attendance_record", "salary_slip", "users_projects", "users", "project", "department"}) {
            jdbc.update("delete from " + table);
        }
        engineering = department("Engineering");
        design = department("Design");
        payments = project("Payments");
        branding = project("Branding");
        admin = factory.createUser(Role.ADMIN);
        admin.setName("Ada Admin");
        admin.setUsername("ada");
        admin.setPasswordHash(encoder.encode(PASSWORD));
        admin = users.save(admin);
        vikram = person("Vikram Rao", "vikram", Role.MANAGER, engineering, null);
        asha = person("Asha Nair", "asha", Role.EMPLOYEE, engineering, payments);
        meera = person("Meera Iyer", "meera", Role.MANAGER, design, null);
        rohan = person("Rohan Das", "rohan", Role.EMPLOYEE, design, branding);
    }

    Department department(String name) {
        Department d = new Department();
        d.setDeptName(name);
        d.setLocation("Bengaluru");
        return departments.save(d);
    }

    Project project(String title) {
        Project p = new Project();
        p.setTitle(title);
        return projects.save(p);
    }

    Employee person(String name, String username, Role role, Department department, Project project) {
        Employee e = (Employee) factory.createUser(role);
        e.setName(name);
        e.setUsername(username);
        e.setPasswordHash(encoder.encode(PASSWORD));
        e.setDepartment(department);
        if (project != null) e.getProjects().add(project);
        return employees.save(e);
    }

    static RequestPostProcessor as(User u) {
        return user(new CemsUser(u));
    }

    /** Runs a service call as this person, on the current thread. */
    static <T> T callAs(User u, Callable<T> call) throws Exception {
        CemsUser principal = new CemsUser(u);
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
        try {
            return call.call();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /** A shift clocked in at 09:00 on this day and never clocked out. */
    AttendanceRecord openShift(Employee e, java.time.LocalDate day) {
        AttendanceRecord a = new AttendanceRecord();
        a.setEmployee(e);
        a.setDate(day);
        a.setTimeIn(java.time.LocalTime.of(9, 0));
        return attendance.save(a);
    }

    int balance(Employee e) {
        return employees.findById(e.getId()).orElseThrow().getLeaveBalance();
    }

    /** Starts n copies of the task at the same moment and returns what each one returned. */
    static <T> List<T> together(int n, Callable<T> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<T>> results = new ArrayList<>();
            for (int i = 0; i < n; i++) results.add(pool.submit(() -> { go.await(); return task.call(); }));
            go.countDown();
            List<T> out = new ArrayList<>();
            for (Future<T> f : results) out.add(f.get(20, TimeUnit.SECONDS));
            return out;
        } finally {
            pool.shutdownNow();
        }
    }
}
