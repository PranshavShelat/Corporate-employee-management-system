# CEMS: Corporate Employee Management System

A role-based HR web application built with **Spring Boot**, **Spring Security**, **Spring Data JPA** and **Thymeleaf**, backed by **MySQL**. CEMS covers day-to-day workforce tasks: accounts, departments, projects, attendance, leave and payroll. It began as an **Object-Oriented Analysis & Design (OOAD)** mini-project, and its code applies GoF design patterns, GRASP principles and SOLID principles.

![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.12-6DB33F?logo=springboot)
![Spring Security](https://img.shields.io/badge/Spring%20Security-6.2-6DB33F?logo=springsecurity)
![MySQL](https://img.shields.io/badge/MySQL-8.x-4479A1?logo=mysql&logoColor=white)
![Thymeleaf](https://img.shields.io/badge/Thymeleaf-3.1-005F0F?logo=thymeleaf)

![The administrator's overview: headline counts, leave waiting for a decision, who is in today, departments and project progress](docs/screenshots/admin-dashboard.png)

---

## Table of Contents

- [Features](#features)
- [Security model](#security-model)
- [Roles matrix](#roles-matrix)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Domain model](#domain-model)
- [Design patterns](#design-patterns)
- [GRASP principles](#grasp-principles)
- [SOLID principles](#solid-principles)
- [Getting started](#getting-started)
- [Upgrading a database from an older version](#upgrading-a-database-from-an-older-version)
- [Configuration](#configuration)
- [HTTP endpoints](#http-endpoints)
- [Tests](#tests)
- [Project structure](#project-structure)
- [Known limitations](#known-limitations)

---

## Features

CEMS has three roles. Everyone signs in at `/login` and lands on an overview made for their role.

### Administrator
| Area | What they can do |
|---|---|
| **Overview** | Headcount, managers, departments and who is clocked in today; leave waiting for a decision, with approve and reject buttons; departments and project progress at a glance |
| **People** | Add employees and managers with a first password, edit name, username and department, assign and remove projects, reset a password, delete a person (after a confirmation step) |
| **Departments** | Add departments with a location, see each department's people, delete a department (its people stay, without a department) |
| **Projects** | Add, rename, **clone** and delete projects; see who is on each one |
| **Leave** | Approve or reject pending requests; see every decided request |
| **Attendance** | Every shift, with clock-in and clock-out times and hours worked |
| **Payroll** | Issue a monthly payslip (basic pay, tax, net pay) and see every slip issued |

### Employee
- **Clock in and out** once a day from the overview; hours are calculated on clock-out.
- **Request leave.** The days come off the balance (20 by default) as soon as the request is made, and come back if it is rejected or they cancel it while it is pending. Requests can't end before they start, start more than 30 days ago, end more than 365 days ahead, exceed the balance or overlap another request that isn't rejected or cancelled.
- See their **projects** and update progress (0–100%) on the ones they are assigned to.
- See their **leave history**, **attendance** and **payslips**.
- **Change their password**.

### Manager
- Everything an employee can do, plus **My team**: today's status, projects and leave balance for each person in their own department, and a page per team member with their projects, leave and attendance. Managers don't see pay.

### Interface
- Server-rendered Thymeleaf pages built from shared fragments, with one stylesheet and **no JavaScript**.
- The same layout on every page: a side menu on wide screens and a menu button below 900px. Tables become labelled records on phones. Checked at 375, 768 and 1440px with no sideways scrolling.
- Form mistakes are shown beside the field, and the page keeps what was typed (except passwords). Empty lists explain what to do next. Status badges use text as well as colour.
- Labels on every field, a skip link, visible keyboard focus and text that meets WCAG AA contrast.

| Manager | Employee on a phone |
|---|---|
| ![A manager's overview with today's shift, the team's status and their own projects, leave and payslip](docs/screenshots/manager-dashboard.png) | ![An employee's overview on a phone with the clock-out button, project progress and recent leave](docs/screenshots/mobile-employee.png) |

---

## Security model

- **Sign-in** is handled by Spring Security's form login at `POST /login`; sign-out is `POST /logout`. Usernames are matched without regard to case. After a failed sign-in the page shows one message for every cause, so it doesn't reveal which usernames exist.
- **Passwords** are stored as **BCrypt** hashes in `users.password_hash`. Staff passwords need at least 8 characters, the administrator's at least 12, and none may be longer than 72 bytes (BCrypt's limit). Hashes never reach a page, the model or the session.
- **Deny by default.** Each URL prefix is tied to a role in `SecurityConfig`, and anything not listed is refused. A signed-in person who asks for an address no page answers, outside `/admin`, `/team` and `/me`, sees "Not found" (404) rather than a refusal; inside those areas anyone without the role is refused alike, so which addresses exist there isn't revealed. The services check again with `@PreAuthorize`, so a mistake in one layer is caught by the other.
- **Scope.** A manager sees only their own department; an employee sees only their own records. Ids in forms and URLs are checked against the signed-in person, so changing an id in a request can't reach someone else's data: records outside a person's scope return 404.
- **Roles come from the account type**, not from a column a person could edit. The administrator is a separate account type and isn't an employee.
- **The first administrator** is created at startup from `CEMS_ADMIN_USERNAME` and `CEMS_ADMIN_PASSWORD` (see [Configuration](#configuration)). There is no default account and no default password. If no administrator exists and the variables are missing, weak or name a taken username, the log says so with an `ERROR` line and nothing is created. Once an administrator exists the variables are ignored.
- **Sessions.** The session id changes at sign-in. Sessions end after 30 minutes idle. Deleting a person or resetting their password signs them out everywhere; changing your own password signs out your other sessions. The cookie is `HttpOnly` and `SameSite=Lax`, and `Secure` when `CEMS_COOKIE_SECURE=true`.
- **CSRF** tokens are required on every `POST`, including sign-in and sign-out. A form left open past the session timeout sends you back to sign in. A form larger than the server accepts (2 MB) loses its fields, token included, and is answered with "That was too large" (413).
- **Reading a page never changes data**: every change is a `POST`.
- **Headers.** A Content Security Policy with `script-src 'none'`, `frame-ancestors 'none'` and a same-origin referrer policy. Error pages never show stack traces or messages.
- **Leave decisions** are only possible on a pending request, and only `APPROVED` or `REJECTED` are accepted. The request row is locked while it is decided, so two rejections, or a rejection and a cancellation, at the same moment still refund the days once.
- **Database credentials** are not in the repository: they come from environment variables or an ignored local file.

---

## Roles matrix

| Area | Administrator | Manager | Employee |
|---|:-:|:-:|:-:|
| Overview (`/`) and change own password | ✓ | ✓ | ✓ |
| People, departments, projects (`/admin/...`) | ✓ | | |
| Decide leave, all attendance, payroll (`/admin/...`) | ✓ | | |
| Own projects, leave, attendance, payslips (`/me/...`) | | ✓ | ✓ |
| Own department's team (`/team/...`) | | ✓ (own department only) | |

The administrator has no projects, leave, attendance or pay of their own, so the `/me/` pages are refused to them.

---

## Tech stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2.12 (Spring Framework 6.1) |
| Security | Spring Security 6.2, BCrypt |
| Web | Spring Web MVC, embedded Apache Tomcat 10.1 |
| Views | Thymeleaf 3.1 with the Spring Security extras, one CSS file, no JavaScript |
| Validation | Jakarta Bean Validation (Hibernate Validator 8) |
| Persistence | Spring Data JPA, Hibernate ORM 6.4 |
| Database | MySQL 8 (`mysql-connector-j` 8.3); H2 in memory for tests |
| Boilerplate | Project Lombok (`@Getter`/`@Setter` only) |
| Build | Apache Maven |

[`pom.xml`](pom.xml) is the dependency manifest; [`requirements.txt`](requirements.txt) is a readable summary.

---

## Architecture

```
┌──────────────────────────────────────────────────────────────────┐
│  Views        templates/**  (Thymeleaf fragments + one CSS file)  │
├──────────────────────────────────────────────────────────────────┤
│  Security     SecurityConfig: URL rules, sign-in, CSRF, sessions  │
├──────────────────────────────────────────────────────────────────┤
│  Controllers  10 feature controllers, form objects in forms/      │
├──────────────────────────────────────────────────────────────────┤
│  Services     @PreAuthorize + @Transactional; return view records │
├──────────────────────────────────────────────────────────────────┤
│  Domain       models/* + patterns/*                               │
├──────────────────────────────────────────────────────────────────┤
│  Repositories Spring Data JPA, row locks where balances change    │
├──────────────────────────────────────────────────────────────────┤
│  Database     MySQL (schema kept up to date by Hibernate)         │
└──────────────────────────────────────────────────────────────────┘
```

- **Controllers** are thin. Each validates a form, calls one service method and either redirects with a notice (Post/Redirect/Get) or shows the page again with the errors.
- **Services** hold the rules and transactions. They return immutable records from `dto/Views.java`, never entities, and `spring.jpa.open-in-view` is off, so pages can't load data by accident.
- **Startup tasks** in `security/` run in order: upgrade plain-text passwords, create the first administrator, then add the unique username and department name indexes.

---

## Domain model

```mermaid
classDiagram
    direction LR
    class User {
        <<abstract>>
        Long id
        String username
        String name
        String passwordHash
        getRole() Role
    }
    class Administrator
    class Employee {
        int leaveBalance = 20
        createLeaveRequest(reason, start, end) LeaveRequest
    }
    class Manager
    class Department {
        String deptName
        String location
    }
    class Project {
        String title
        int progressPercent
        clone() Project
    }
    class LeaveRequest {
        LocalDate startDate
        LocalDate endDate
        LeaveStatus status
        approve()
        reject()
    }
    class AttendanceRecord {
        LocalDate date
        LocalTime timeIn
        LocalTime timeOut
        float hoursWorked
        calculateHours()
    }
    class SalarySlip {
        String month
        LocalDate issuedOn
        double basicPay
        double tax
        double netPay
        generate(TaxStrategy)
    }
    class TaxStrategy {
        <<interface>>
        calculateTax(basicPay) double
    }
    class LowTaxStrategy

    User <|-- Administrator
    User <|-- Employee
    Employee <|-- Manager
    Department "1" <-- "*" Employee : belongs to
    Employee "*" -- "*" Project : assigned to
    Employee "1" *-- "*" LeaveRequest
    Employee "1" *-- "*" AttendanceRecord
    Employee "1" *-- "*" SalarySlip
    SalarySlip ..> TaxStrategy : uses
    TaxStrategy <|.. LowTaxStrategy
```

All accounts live in one `users` table (JPA `SINGLE_TABLE` inheritance) and the `user_type` column (`ADMIN`, `EMPLOYEE`, `MANAGER`) decides the role.

---

## Design patterns

| Pattern | Where | How it is used |
|---|---|---|
| **Factory** | [`patterns/UserFactory.java`](src/main/java/cems/patterns/UserFactory.java) | `createUser(role)` returns an `Administrator`, `Manager` or `Employee`. `EmployeeService` uses it to add people and `AdminBootstrap` to create the first administrator; nothing else calls `new` on a user type. |
| **Builder** | [`models/SalarySlip.java`](src/main/java/cems/models/SalarySlip.java) → `SalarySlip.Builder` | `PayrollService` builds each slip with `new SalarySlip.Builder().withEmployee(e).withBasicPay(p).build()`. The builder fills in the month and issue date and refuses a slip without a person or pay. |
| **Strategy** | [`patterns/TaxStrategy.java`](src/main/java/cems/patterns/TaxStrategy.java), [`patterns/LowTaxStrategy.java`](src/main/java/cems/patterns/LowTaxStrategy.java) | `SalarySlip.generate(TaxStrategy)` hands the tax sum to the strategy. `LowTaxStrategy` (a flat 10%) is a Spring bean injected into `PayrollService`, which only knows the interface. |
| **Prototype** | [`models/Project.java`](src/main/java/cems/models/Project.java) → `clone()` | **Clone project** copies a project as a new row at 0% with nobody assigned and "(Clone)" added to the title. |

Framework and architectural patterns: MVC, Repository (Spring Data), dependency injection, Post/Redirect/Get, and a service layer.

---

## GRASP principles

| Principle | Where | Explanation |
|---|---|---|
| **Creator** | `Employee.createLeaveRequest(...)` | An employee owns its leave requests, so it creates them: it sets the dates, the `PENDING` status and takes the days off its own balance. `LeaveService` calls it. |
| **Information Expert** | `AttendanceRecord.calculateHours()`, `SalarySlip.generate()`, `LeaveRequest.reject()` | The object holding the data does the work: the record has the times, the slip has the pay, and the request knows how many days to give back. |
| **Controller** | The feature controllers in `controllers/` | Each receives one area's requests and hands them to a service. |
| **Polymorphism** | `User.getRole()`, `TaxStrategy` | Each account type reports its own role; tax rules vary by implementation rather than by `if` statements. |
| **Pure Fabrication** | `UserFactory`, the services, the repositories | Not domain concepts; they keep creation, transactions and storage out of the entities. |
| **Indirection** and **Protected Variations** | Repositories, `TaxStrategy` | Services don't depend on the database, and payroll doesn't depend on any one tax rule. |

---

## SOLID principles

| Principle | Application in CEMS |
|---|---|
| **Single Responsibility** | One controller and one service per area; `PasswordPolicy`, `SessionControl` and each startup task do one job. |
| **Open/Closed** | A new tax rule is a new `TaxStrategy` bean; `SalarySlip` and `PayrollService` don't change. |
| **Liskov Substitution** | A `Manager` works wherever an `Employee` is expected: leave, attendance, projects and payroll. |
| **Interface Segregation** | `TaxStrategy` has one method; there is one repository per entity. |
| **Dependency Inversion** | Services depend on repository interfaces and the `TaxStrategy` abstraction, injected through constructors. |

---

## Getting started

### Prerequisites

| Tool | Version | Check |
|---|---|---|
| JDK | 17 | `java -version` |
| Maven | 3.6.3 or later | `mvn -v` |
| MySQL Server | 8.0 or later | `mysql --version` |

The build and tests have been run on JDK 17 (Eclipse Temurin) with MySQL 8.4.

### 1. Clone the repository

```bash
git clone https://github.com/PranshavShelat/Corporate-employee-management-system.git
cd Corporate-employee-management-system
```

### 2. Create the database

```sql
CREATE DATABASE cems;
```

Hibernate creates and updates the tables on startup.

### 3. Give the app its database login

Either set environment variables:

```bash
export SPRING_DATASOURCE_USERNAME=cems
export SPRING_DATASOURCE_PASSWORD='your-database-password'
```

or create `application-local.properties` in the project root (it is gitignored and imported at startup if present):

```properties
spring.datasource.username=cems
spring.datasource.password=your-database-password
```

### 4. Choose the first administrator

```bash
export CEMS_ADMIN_USERNAME=your.name
export CEMS_ADMIN_PASSWORD='at-least-12-characters'
export CEMS_ADMIN_NAME='Your Name'   # optional
```

These are read only while no administrator exists. After the first start you can unset them and change the password from **Change password** in the app.

### 5. Run

```bash
mvn spring-boot:run
```

or build and run the JAR:

```bash
mvn clean package
java -jar target/cems-0.0.1-SNAPSHOT.jar
```

Open **http://localhost:8080** and sign in as the administrator. Add departments and projects, then add people with a first password and give it to them; they can change it after signing in.

---

## Upgrading a database from an older version

Older versions stored passwords in plain text and had a built-in `admin`/`admin` login. On its first start against such a database, this version:

1. **Hashes every plain-text password** with BCrypt into the new `password_hash` column and clears the old `password` column, one account at a time. People sign in with the password they already had. An account whose old password was blank is locked until an administrator sets a new one. If any account can't be upgraded, the app stops rather than start half-upgraded.
2. **Ignores the old `role` column**, so a row edited to say `ADMIN` grants nothing. Roles come from the account type.
3. **Creates the first administrator** from the variables above. The old `admin`/`admin` login no longer works.
4. **Adds a unique index on `username`.** If several accounts share a username, the log names it, those accounts can't sign in, and the index is added at the next start once an administrator has renamed them.
5. **Adds a unique index on department names.** It compares names the way the column's collation does (on MySQL's default `utf8mb4_0900_ai_ci`, ignoring case and accents, like the check made when a department is added). If two departments already share a name, nothing is changed: the log says how many, new departments are still checked, and the index is added at the next start once an administrator has deleted all but one of each.
6. Shows any leave status it doesn't recognise as "Unknown" instead of failing.

**Before upgrading, back up the database.** The upgrade is one-way: older versions can't read the hashed passwords. Old backups and MySQL binary logs still contain the plain-text passwords, so delete what you don't need and ask people to change their passwords.

---

## Configuration

| Variable | Purpose |
|---|---|
| `SPRING_DATASOURCE_URL` | JDBC URL (default `jdbc:mysql://localhost:3306/cems`) |
| `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | Database login |
| `CEMS_ADMIN_USERNAME`, `CEMS_ADMIN_PASSWORD` | First administrator, read only while none exists. Password at least 12 characters |
| `CEMS_ADMIN_NAME` | Optional display name for that administrator |
| `CEMS_COOKIE_SECURE` | Set to `true` when the app is served over HTTPS |

---

## HTTP endpoints

40 application endpoints, plus `POST /login` and `POST /logout` from Spring Security. Every `POST` needs a CSRF token. **A** = administrator, **M** = manager, **E** = employee.

| Method | Path | Who | Purpose |
|---|---|---|---|
| `GET` | `/login` | Anyone | Sign-in page |
| `GET` | `/` | A M E | Overview for the role |
| `GET` `POST` | `/account/password` | A M E | Change own password |
| `GET` | `/admin/people` | A | Everyone with role, department, projects and leave left |
| `GET` | `/admin/people/new` | A | Form to add a person |
| `POST` | `/admin/people` | A | Add an employee or manager |
| `GET` `POST` | `/admin/people/{id}` | A | Person page; save name, username, department |
| `POST` | `/admin/people/{id}/password` | A | Set a new password |
| `POST` | `/admin/people/{id}/projects` | A | Assign a project |
| `POST` | `/admin/people/{id}/projects/{projectId}/remove` | A | Remove from a project |
| `POST` | `/admin/people/{id}/delete` | A | Delete the person and their records |
| `GET` `POST` | `/admin/departments` | A | List and add departments |
| `GET` | `/admin/departments/{id}` | A | Department and its people |
| `POST` | `/admin/departments/{id}/delete` | A | Delete a department |
| `GET` `POST` | `/admin/projects` | A | List and add projects |
| `GET` | `/admin/projects/{id}` | A | Project and its people |
| `POST` | `/admin/projects/{id}/rename` | A | Rename |
| `POST` | `/admin/projects/{id}/clone` | A | Clone (Prototype) |
| `POST` | `/admin/projects/{id}/delete` | A | Delete |
| `GET` | `/admin/leave` | A | Pending and decided leave |
| `POST` | `/admin/leave/{id}/decision` | A | Approve or reject a pending request |
| `GET` | `/admin/attendance` | A | All shifts |
| `POST` | `/admin/attendance/{id}/close` | A | Close a shift left open from an earlier day, at the time the person left |
| `GET` `POST` | `/admin/payroll` | A | Payslips issued; issue one (Builder + Strategy) |
| `GET` | `/me/projects` | M E | Own projects |
| `POST` | `/me/projects/{id}/progress` | M E | Update progress on an assigned project |
| `GET` `POST` | `/me/leave` | M E | Own requests; request leave |
| `POST` | `/me/leave/{id}/cancel` | M E | Cancel an own pending request; the days come back |
| `GET` | `/me/attendance` | M E | Own shifts |
| `POST` | `/me/attendance/clock-in`, `/me/attendance/clock-out` | M E | Clock in or out for today |
| `GET` | `/me/payslips` | M E | Own payslips |
| `GET` | `/team` | M | Own department's team |
| `GET` | `/team/{id}` | M | One team member (own department only) |

When a form has a mistake, the page is shown again at the address the form posted to. So that a refresh or a bookmark of that address doesn't fail, `GET` on `/admin/people/{id}/password`, `/admin/people/{id}/projects`, `/admin/projects/{id}/rename`, `/admin/attendance/{id}/close` and `/me/projects/{id}/progress` redirects to the page the form is on. Those redirects aren't counted above.

Every other URL is refused.

---

## Tests

```bash
mvn test
```

**284 tests**, run against an in-memory H2 database (MySQL mode) that the test setup creates itself. The test configuration replaces `application.properties`, never reads `application-local.properties` and ignores `SPRING_DATASOURCE_*` variables, so the tests can't reach a real database. `TestDatabaseTest` checks this.

| Class | What it covers |
|---|---|
| `RoleAccessTest` | Every endpoint for the administrator, a manager, an employee and a signed-out visitor (148 cases), from a table written by hand; fails if an endpoint is added without an entry |
| `LoginTest` | Sign-in per role, wrong passwords, the old `admin`/`admin`, a hash used as a password, accounts without a password, session id change, sign-out by `POST` only, CSRF on every form, sessions ended by password changes and deletion, the typed username kept after a failure |
| `ScopeTest` | Managers limited to their own department, employees to their own records, ids in forms and URLs, and services refusing another person's id |
| `LeaveTest` | Rejecting twice refunds once, decisions are final, only approve and reject are accepted, simultaneous rejections and simultaneous requests (threads), date rules, unrecognised old statuses |
| `AccountSetupTest` | Plain-text password upgrade, the old role column granting nothing, first-administrator creation and its error messages, the username index |
| `AdminTest` | Adding, editing and deleting people, departments and projects, payroll, clocking in and out, and that reading a page changes nothing |
| `PatternsTest` | Factory, Builder, Strategy, Prototype, Creator and Information Expert doing their jobs |

The upgrade path was also tried by hand against MySQL 8.4: a database created by the previous version (plain-text passwords, duplicate usernames, a row with `role` edited to `ADMIN`, a blank password, an unknown leave status) was opened with this version and checked as described in [Upgrading](#upgrading-a-database-from-an-older-version).

---

## Project structure

```
src/main/java/cems/
├── CemsApp.java
├── controllers/     10 controllers: Login, Dashboard, Account, People, Department, Project,
│                    Attendance, Leave, Payroll, Team; FormErrors helper
├── services/        Employee, Account, Department, Project, Attendance, Leave, Payroll, Team, Dashboard;
│                    ViewMapper (entities to view records), Usernames, NotFoundException, RuleViolation
├── security/        SecurityConfig, CemsUser, CemsUserDetailsService, SessionControl, PasswordPolicy,
│                    LegacyPasswordUpgrade, AdminBootstrap, UsernameIndex
├── repositories/    User, Administrator, Employee, Department, Project, Leave, Attendance, SalarySlip
├── models/          User, Administrator, Employee, Manager, Department, Project, LeaveRequest, LeaveStatus,
│                    AttendanceRecord, SalarySlip, Role
├── patterns/        UserFactory, TaxStrategy, LowTaxStrategy
├── dto/Views.java   Read-only records the pages are built from
└── forms/           Form objects with validation rules
src/main/resources/
├── application.properties
├── static/          css/app.css, favicon.svg
└── templates/       fragments/ (layout, shared parts), login, error pages, account/, admin/, me/, team/
src/test/java/cems/  the test classes above, with TestDatabase and IntegrationTest fixtures
```

---

## Known limitations

- **One tax rule.** Every payslip uses the flat 10% `LowTaxStrategy`; there are no brackets or deductions.
- **Money is stored as `double`.** Amounts are rounded for display, but a decimal type would be safer.
- **Several payslips can be issued for the same person and month.**
- **Leave counts calendar days**, weekends and holidays included.
- **Each person can clock in once a day.** A shift left open past midnight stays open until it is closed: clocking out counts the hours until then, and an administrator can instead close it at the time the person left, on the Attendance page. Nobody can clock in again while an earlier shift is open.
- **No limit on failed sign-ins**: there is no lockout or rate limiting yet.
- **One administrator.** The bootstrapped administrator can change their own password, but administrators can't be added or managed in the app.
- **A person's role can't be changed** after they are added (employee to manager or back).
- **The schema is managed by Hibernate's `ddl-auto=update`**, not by migrations such as Flyway, and the startup tasks do the data upgrades.
- **Spring Boot 3.2 is out of open-source support.** Moving to a supported line is the next upgrade.
- **No Maven wrapper**, so Maven has to be installed.
- **Delete confirmations don't close with Esc or a tap outside**, since there is no JavaScript. Cancel (or the Delete button above it) closes one; Cancel does it by reloading the page.
