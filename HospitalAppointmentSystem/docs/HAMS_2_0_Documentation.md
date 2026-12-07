# HAMS 2.0 – Architecture, UML, ER & Software Documentation

## 1. Software Requirements Specification (SRS)
- **Purpose:** Upgrade HAMS 1.0 (file-based Swing appointment tracker) into an enterprise-grade, multi-role Hospital Management & Appointment Intelligence desktop application.
- **Functional Modules:** Authentication & RBAC, Dashboard & JFreeChart Analytics, Patient Management, Doctor & Leave Management, Department Management, Intelligent Appointment Scheduling, Queue & Token Management, Electronic Medical Records (Demo), Prescriptions (Demo + PDF), Billing & Payments, Notification Center (`ScheduledExecutorService`), Statistical Demand Analytics, Multi-Format Reporting (PDF/Excel/CSV), Audit Logs, and System Settings/Backup.
- **Non-Functional Requirements:** Non-blocking Swing EDT (`SwingWorker`), BCrypt password hashing, JDBC `PreparedStatement`s + transactions, HikariCP pooling, and automated JUnit 5 verification.

## 2. OOP Concepts & Design Patterns Demonstrated
- **Abstraction & Inheritance:** `Person` (abstract) -> `Staff` (abstract) -> `Doctor`, `Receptionist`; `Patient` extends `Person`.
- **Polymorphism:** `Person#getRoleLabel()` overridden by subclasses; `ReportGenerator` (`PdfReportGenerator`, `ExcelReportGenerator`, `CsvReportGenerator`); `AppointmentOperations`, `NotificationService`, `PaymentProcessor`.
- **Encapsulation & Composition:** Private fields with validation; `Invoice` composes `List<InvoiceItem>`; `Prescription` composes `List<PrescriptionItem>`; `Appointment` links `Patient`, `Doctor`, and `Department`.
- **Design Patterns:**
  - **Singleton:** `DatabaseManager`, `SessionManager`
  - **DAO:** `UserDao`, `PatientDao`, `DoctorDao`, `DepartmentDao`, `AppointmentDao`, `QueueDao`, `ClinicalDao`, `BillingDao`, `NotificationDao`, `AuditLogDao`, `SettingsDao`
  - **MVC:** `hospital.model` / `hospital.service` / `hospital.ui`
  - **Strategy / Factory:** `ReportExportService.forFormat(format)` returning `ReportGenerator`

## 3. UML Class Diagram (Core Domain)
```mermaid
classDiagram
    class Person {
        <<abstract>>
        -int id
        -String code
        -String fullName
        +getRoleLabel()* String
    }
    class Staff {
        <<abstract>>
        -int departmentId
        -LocalDate joiningDate
    }
    class Patient {
        -LocalDate dateOfBirth
        -int age
        -String bloodGroup
        +getRoleLabel() String
    }
    class Doctor {
        -String specialization
        -BigDecimal consultationFee
        +getRoleLabel() String
    }
    class Receptionist {
        -String deskNumber
        +getRoleLabel() String
    }
    class Appointment {
        -String appointmentId
        -AppointmentStatus status
        -LocalDate appointmentDate
    }
    class Invoice {
        -BigDecimal totalAmount
        -PaymentStatus paymentStatus
        +recalculateTotals()
    }
    Person <|-- Patient
    Person <|-- Staff
    Staff <|-- Doctor
    Staff <|-- Receptionist
    Patient "1" --> "*" Appointment
    Doctor "1" --> "*" Appointment
    Appointment "0..1" --> "0..1" Invoice
```

## 4. Entity-Relationship (ER) Overview
```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : assigned
    DEPARTMENTS ||--o{ DOCTORS : employs
    PATIENTS ||--o{ APPOINTMENTS : books
    DOCTORS ||--o{ APPOINTMENTS : attends
    APPOINTMENTS ||--o| QUEUE_TOKENS : checks_in
    APPOINTMENTS ||--o| CONSULTATIONS : produces
    CONSULTATIONS ||--o{ PRESCRIPTIONS : issues
    PATIENTS ||--o{ INVOICES : billed
    INVOICES ||--o{ PAYMENTS : receives
```

## 5. Booking Sequence Diagram
```mermaid
sequenceDiagram
    actor Staff
    participant UI as AppointmentsPanel
    participant Svc as AppointmentService
    participant Dao as AppointmentDao
    participant DB as MySQL / H2
    Staff->>UI: Click Book
    UI->>Svc: bookAppointment(a) via SwingWorker
    Svc->>Svc: validateSchedulingRules()
    Svc->>Dao: createTransactional(a)
    Dao->>DB: BEGIN + INSERT appointments (unique active_slot_key) + INSERT status_history + COMMIT
    DB-->>Dao: Generated ID
    Dao-->>Svc: Appointment
    Svc-->>UI: Update Table & Notify
```
