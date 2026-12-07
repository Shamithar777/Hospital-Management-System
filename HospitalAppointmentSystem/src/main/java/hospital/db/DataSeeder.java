package hospital.db;

import hospital.dao.*;
import hospital.model.*;
import hospital.model.enums.*;
import hospital.security.PasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Idempotent demonstration database seeder and HAMS 1.0 appointments.txt migrator.
 * Generates 100+ patients, 12 departments, 12 doctors, 300+ appointments, queue tokens,
 * consultations, prescriptions, invoices, notifications, and audit logs.
 */
public class DataSeeder {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final String[] TIME_SLOTS = {
        "09:00 AM", "10:00 AM", "11:00 AM", "12:00 PM",
        "02:00 PM", "03:00 PM", "04:00 PM"
    };

    private final DatabaseManager db;

    public DataSeeder() {
        this(DatabaseManager.getInstance());
    }

    public DataSeeder(DatabaseManager db) {
        this.db = db;
    }

    public void seedIfEmpty() {
        if (hasExistingData()) {
            alignUniformSeedInvoicesIfNeeded();
            migrateLegacyAppointments();
            return;
        }
        seedAll();
        migrateLegacyAppointments();
    }

    public void resetDemoDatabase() {
        log.warn("Resetting demonstration database...");
        String[] tables = {
            "login_history", "audit_logs", "notifications", "payments", "invoice_items", "invoices",
            "prescription_items", "prescriptions", "diagnoses", "allergies", "medical_records",
            "consultations", "queue_tokens", "appointment_status_history", "appointments",
            "doctor_leaves", "doctor_schedules", "doctor_departments", "doctors", "patients",
            "departments", "user_roles", "role_permissions", "permissions", "roles", "users", "system_settings"
        };
        try (Connection conn = db.getConnection(); Statement st = conn.createStatement()) {
            st.execute("SET FOREIGN_KEY_CHECKS = 0");
            for (String t : tables) {
                st.execute("DELETE FROM " + t);
            }
            st.execute("SET FOREIGN_KEY_CHECKS = 1");
        } catch (SQLException e) {
            throw new RuntimeException("Failed to reset demo database: " + e.getMessage(), e);
        }
        seedAll();
        migrateLegacyAppointments();
    }

    private boolean hasExistingData() {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) > 0;
        } catch (SQLException e) {
            return false;
        }
    }

    private void seedAll() {
        log.info("Seeding HAMS 2.0 demonstration database...");
        seedSettings();
        seedRoles();

        UserDao userDao = new UserDao(db);
        // 1 Super Admin + 2 Admins + 4 Receptionists
        User superAdmin = createUser(userDao, "superadmin", "super123", "Dr. Rajeshwar Rao (Super Admin)",
                "superadmin@hams.demo", "9800000001", RoleType.SUPER_ADMIN);
        User admin1 = createUser(userDao, "admin", "admin123", "System Administrator",
                "admin@hams.demo", "9800000002", RoleType.ADMIN);
        createUser(userDao, "admin2", "admin123", "Operations Admin",
                "ops.admin@hams.demo", "9800000003", RoleType.ADMIN);

        for (int i = 1; i <= 4; i++) {
            createUser(userDao, "reception" + i, "recep123", "Reception Desk " + i,
                    "reception" + i + "@hams.demo", "980000001" + i, RoleType.RECEPTIONIST);
        }

        // 12 Departments
        DepartmentDao deptDao = new DepartmentDao(db);
        List<Department> departments = seedDepartments(deptDao);

        // 12 Doctors (preserving all 11 HAMS 1.0 doctors + 1 Neurology doctor)
        DoctorDao docDao = new DoctorDao(db);
        List<Doctor> doctors = seedDoctors(docDao, userDao, departments);

        // 105 Fictional Patients (first 20 also get patient portal accounts)
        PatientDao patDao = new PatientDao(db);
        List<Patient> patients = seedPatients(patDao, userDao);

        // 320 Appointments (historical, today, upcoming) without slot conflicts
        List<Appointment> appointments = seedAppointments(patients, doctors);

        // 22 Queue Tokens for today
        seedQueueTokens(appointments, patients, doctors);

        // 55 Consultations, Medical Records, Allergies, and 35 Demo Prescriptions
        seedClinicalData(appointments, patients, doctors);

        // 110 Invoices & Payments
        seedBilling(appointments, patients, doctors, admin1.getUserId());

        // 24 Notifications & 55 Audit Logs
        seedNotificationsAndAudits(superAdmin.getUserId(), admin1.getUserId());

        log.info("Seeding complete: {} departments, {} doctors, {} patients, {} appointments.",
                departments.size(), doctors.size(), patients.size(), appointments.size());
    }

    private User createUser(UserDao dao, String username, String password, String fullName,
                            String email, String phone, RoleType role) {
        User u = new User();
        u.setUsername(username);
        u.setPasswordHash(PasswordHasher.hash(password));
        u.setFullName(fullName);
        u.setEmail(email);
        u.setPhone(phone);
        u.setActive(true);
        return dao.createUser(u, role);
    }

    private void seedSettings() {
        SettingsDao s = new SettingsDao(db);
        s.set("hospital.name", "HAMS Multi-Specialty Hospital");
        s.set("hospital.address", "100 Health Avenue, Bengaluru, KA 560001");
        s.set("hospital.phone", "+91-80-4000-2020");
        s.set("hospital.currency", "INR");
        s.set("hospital.tax_rate", "5.00");
        s.set("appointment.default_duration", "30");
        s.set("ui.theme", "DARK");
    }

    private void seedRoles() {
        String sql = "INSERT INTO roles (role_name, description) VALUES (?, ?)";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            for (RoleType r : RoleType.values()) {
                ps.setString(1, r.name());
                ps.setString(2, r.getDisplayName());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to seed roles", e);
        }
    }

    private List<Department> seedDepartments(DepartmentDao deptDao) {
        String[][] defs = {
            {"General Medicine", "Primary care, fever, chronic illness & preventive health", "500.00"},
            {"Cardiology", "Heart, blood pressure, ECG & vascular care", "900.00"},
            {"Orthopedics", "Bone, joint, spine & sports injury care", "800.00"},
            {"Pediatrics", "Infant, child & adolescent healthcare", "600.00"},
            {"Dermatology", "Skin, hair & nail treatments", "650.00"},
            {"ENT", "Ear, nose & throat specialists", "650.00"},
            {"Neurology", "Brain, nerve & migraine disorders", "1000.00"},
            {"Oncology", "Cancer screening & oncology consultation", "1200.00"},
            {"Ophthalmology", "Eye care, vision & cataract clinic", "600.00"},
            {"Gynecology", "Women's health & maternity care", "750.00"},
            {"Dentistry", "Dental checkups, root canal & orthodontics", "550.00"},
            {"Physiotherapy", "Rehabilitation, posture & mobility therapy", "500.00"}
        };
        List<Department> list = new ArrayList<>();
        for (String[] d : defs) {
            list.add(deptDao.save(new Department(0, d[0], d[1], new BigDecimal(d[2]), true)));
        }
        return list;
    }

    private List<Doctor> seedDoctors(DoctorDao docDao, UserDao userDao, List<Department> depts) {
        Map<String, Integer> deptMap = new HashMap<>();
        for (Department d : depts) deptMap.put(d.getName(), d.getDepartmentId());

        Object[][] defs = {
            {"Dr. Anita Rao", "General Physician", "General Medicine", "MBBS, MD", 12, "500.00", "dr.anita"},
            {"Dr. Suresh Kumar", "Internal Medicine", "General Medicine", "MBBS, MD", 9, "550.00", "dr.suresh"},
            {"Dr. Ramesh Iyer", "Interventional Cardiologist", "Cardiology", "MBBS, DM (Cardio)", 16, "950.00", "dr.ramesh"},
            {"Dr. Meera Nair", "Clinical Cardiologist", "Cardiology", "MBBS, MD, DNB", 11, "900.00", "dr.meera"},
            {"Dr. Vikram Shetty", "Orthopedic Surgeon", "Orthopedics", "MBBS, MS (Ortho)", 14, "850.00", "dr.vikram"},
            {"Dr. Kavya Reddy", "Joint & Spine Specialist", "Orthopedics", "MBBS, MS (Ortho)", 8, "800.00", "dr.kavya"},
            {"Dr. Sunita Joshi", "Senior Pediatrician", "Pediatrics", "MBBS, MD (Paed)", 13, "650.00", "dr.sunita"},
            {"Dr. Arjun Das", "Pediatrician", "Pediatrics", "MBBS, DCH", 7, "600.00", "dr.arjun"},
            {"Dr. Pooja Menon", "Dermatologist", "Dermatology", "MBBS, MD (Derm)", 10, "650.00", "dr.pooja"},
            {"Dr. Farhan Ali", "ENT Surgeon", "ENT", "MBBS, MS (ENT)", 11, "650.00", "dr.farhan"},
            {"Dr. Lata Hegde", "ENT Specialist", "ENT", "MBBS, DLO", 8, "600.00", "dr.lata"},
            {"Dr. Nisha Kulkarni", "Consultant Neurologist", "Neurology", "MBBS, DM (Neuro)", 12, "1000.00", "dr.nisha"}
        };

        List<Doctor> doctors = new ArrayList<>();
        String[] days = {"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"};
        for (int i = 0; i < defs.length; i++) {
            Object[] row = defs[i];
            String name = (String) row[0];
            String username = (String) row[6];
            User u = createUser(userDao, username, "doctor123", name,
                    username + "@hams.demo", String.format("981000%04d", i + 1), RoleType.DOCTOR);

            Doctor d = new Doctor();
            d.setCode(String.format("DOC%03d", i + 1));
            d.setUserId(u.getUserId());
            d.setFullName(name);
            d.setSpecialization((String) row[1]);
            d.setDepartmentId(deptMap.get((String) row[2]));
            d.setDepartmentName((String) row[2]);
            d.setPhone(u.getPhone());
            d.setEmail(u.getEmail());
            d.setQualification((String) row[3]);
            d.setExperienceYears((Integer) row[4]);
            d.setConsultationFee(new BigDecimal((String) row[5]));
            d.setAppointmentDurationMins(30);
            d.setAvailabilityStatus("AVAILABLE");
            d.setJoiningDate(LocalDate.now().minusYears(3).plusMonths(i));
            d.setActive(true);
            Doctor saved = docDao.save(d);

            for (String day : days) {
                DoctorSchedule s = new DoctorSchedule();
                s.setDoctorId(saved.getId());
                s.setDayOfWeek(day);
                s.setStartTime(LocalTime.of(9, 0));
                s.setEndTime(LocalTime.of(17, 0));
                s.setBreakStart(LocalTime.of(13, 0));
                s.setBreakEnd(LocalTime.of(14, 0));
                s.setActive(true);
                docDao.saveSchedule(s);
            }
            doctors.add(saved);
        }
        return doctors;
    }

    private List<Patient> seedPatients(PatientDao patDao, UserDao userDao) {
        String[] firstNames = {"Aarav", "Vivaan", "Aditya", "Vihaan", "Arjun", "Sai", "Reyansh", "Krishna",
                "Ishaan", "Rohan", "Ananya", "Diya", "Saanvi", "Aadhya", "Pari", "Myra", "Meera", "Kavya",
                "Neha", "Priya", "Rahul", "Siddharth", "Karthik", "Varun", "Pooja", "Sneha", "Nikhil", "Manish"};
        String[] lastNames = {"Sharma", "Verma", "Patel", "Reddy", "Nair", "Iyer", "Rao", "Kulkarni",
                "Joshi", "Gupta", "Menon", "Shetty", "Desai", "Bhat", "Pillai", "Choudhary"};
        String[] bloodGroups = {"O+", "A+", "B+", "AB+", "O-", "A-", "B-", "AB-"};
        String[] genders = {"Male", "Female", "Other"};

        Random rnd = new Random(2026);
        List<Patient> patients = new ArrayList<>();
        for (int i = 1; i <= 105; i++) {
            String fullName = firstNames[i % firstNames.length] + " " + lastNames[(i * 3) % lastNames.length];
            String code = "P" + (100 + i);
            String phone = String.format("9%09d", 700000000 + i);
            String email = "patient" + i + "@example.demo";
            Integer userId = null;
            if (i <= 20) {
                User u = createUser(userDao, "patient" + i, "patient123", fullName, email, phone, RoleType.PATIENT);
                userId = u.getUserId();
            }
            int age = 6 + rnd.nextInt(72);
            LocalDate dob = LocalDate.now().minusYears(age).minusDays(rnd.nextInt(300));
            Patient p = new Patient(0, code, fullName, dob, age,
                    genders[i % 2], phone, email,
                    (10 + i) + " MG Road, Bengaluru",
                    "98000" + String.format("%05d", i),
                    bloodGroups[i % bloodGroups.length],
                    LocalDate.now().minusDays(rnd.nextInt(90)),
                    true);
            p.setUserId(userId);
            patients.add(patDao.save(p));
        }
        return patients;
    }

    private List<Appointment> seedAppointments(List<Patient> patients, List<Doctor> doctors) {
        String[] reasons = {
            "Routine checkup", "Fever and cough", "Blood pressure follow-up", "Knee pain",
            "Annual physical exam", "Migraine headache", "Skin rash", "Ear discomfort",
            "Child vaccination", "Chest discomfort evaluation", "Post-op review", "Allergy consultation"
        };
        AppointmentDao apptDao = new AppointmentDao(db);
        Random rnd = new Random(42);
        Set<String> usedSlots = new HashSet<>();
        List<Appointment> created = new ArrayList<>();
        LocalDate today = LocalDate.now();

        int count = 0;
        for (int attempt = 0; attempt < 900 && count < 320; attempt++) {
            int dayOffset;
            if (count < 240) {
                dayOffset = -1 - rnd.nextInt(55); // historical
            } else if (count < 265) {
                dayOffset = 0; // today
            } else {
                dayOffset = 1 + rnd.nextInt(14); // upcoming
            }
            LocalDate date = today.plusDays(dayOffset);
            if (date.getDayOfWeek().getValue() == 7) continue; // Sunday closed

            Doctor doc = doctors.get(rnd.nextInt(doctors.size()));
            String slot = TIME_SLOTS[rnd.nextInt(TIME_SLOTS.length)];
            String key = doc.getId() + "_" + date + "_" + slot;

            AppointmentStatus status;
            if (dayOffset < 0) {
                int r = rnd.nextInt(100);
                if (r < 72) status = AppointmentStatus.COMPLETED;
                else if (r < 85) status = AppointmentStatus.CANCELLED;
                else if (r < 94) status = AppointmentStatus.NO_SHOW;
                else status = AppointmentStatus.RESCHEDULED;
            } else if (dayOffset == 0) {
                int r = rnd.nextInt(100);
                if (r < 25) status = AppointmentStatus.CHECKED_IN;
                else if (r < 50) status = AppointmentStatus.WAITING;
                else if (r < 75) status = AppointmentStatus.CONFIRMED;
                else status = AppointmentStatus.BOOKED;
            } else {
                status = (rnd.nextBoolean()) ? AppointmentStatus.BOOKED : AppointmentStatus.CONFIRMED;
            }

            if (!status.releasesSlot() && usedSlots.contains(key)) {
                continue;
            }
            if (!status.releasesSlot()) usedSlots.add(key);

            Patient pat = patients.get(rnd.nextInt(patients.size()));
            Appointment a = new Appointment();
            a.setAppointmentId(String.format("APT%03d", count + 10));
            a.setPatientDbId(pat.getId());
            a.setDoctorDbId(doc.getId());
            a.setDepartmentDbId(doc.getDepartmentId());
            a.setAppointmentDate(date);
            a.setTimeSlot(slot);
            a.setDurationMins(doc.getAppointmentDurationMins());
            a.setReason(reasons[rnd.nextInt(reasons.length)]);
            a.setStatus(status);
            a.setPriority(rnd.nextInt(12) == 0 ? "URGENT" : "NORMAL");
            created.add(apptDao.createTransactional(a, null));
            count++;
        }
        return created;
    }

    private void seedQueueTokens(List<Appointment> appointments, List<Patient> patients, List<Doctor> doctors) {
        QueueDao queueDao = new QueueDao(db);
        LocalDate today = LocalDate.now();
        int issued = 0;
        for (Appointment a : appointments) {
            if (today.equals(a.getAppointmentDate()) && issued < 22) {
                QueueToken t = new QueueToken();
                t.setTokenDate(today);
                t.setAppointmentId(a.getDbId());
                t.setPatientId(a.getPatientDbId());
                t.setDoctorId(a.getDoctorDbId());
                t.setDepartmentId(a.getDepartmentDbId());
                t.setPriority(a.getPriority());
                t.setEstimatedWaitMins(10 + (issued % 5) * 8);
                if (issued < 4) t.setStatus(QueueStatus.COMPLETED);
                else if (issued < 7) t.setStatus(QueueStatus.IN_CONSULTATION);
                else if (issued < 10) t.setStatus(QueueStatus.CALLED);
                else t.setStatus(QueueStatus.WAITING);
                queueDao.issueToken(t);
                issued++;
            }
        }
        for (int i = issued; i < 22 && i < patients.size(); i++) {
            Doctor doc = doctors.get(i % doctors.size());
            Patient pat = patients.get(i);
            QueueToken t = new QueueToken();
            t.setTokenDate(today);
            t.setPatientId(pat.getId());
            t.setDoctorId(doc.getId());
            t.setDepartmentId(doc.getDepartmentId());
            t.setPriority(i % 7 == 0 ? "URGENT" : "NORMAL");
            t.setStatus(QueueStatus.WAITING);
            t.setEstimatedWaitMins(15 + (i % 4) * 10);
            queueDao.issueToken(t);
        }
    }

    private void seedClinicalData(List<Appointment> appointments, List<Patient> patients, List<Doctor> doctors) {
        ClinicalDao clinicalDao = new ClinicalDao(db);
        String[] diagnoses = {
            "Seasonal Viral Fever (Demo)", "Essential Hypertension (Demo)", "Acute Sinusitis (Demo)",
            "Mild Osteoarthritis (Demo)", "Allergic Dermatitis (Demo)", "Tension Headache (Demo)"
        };
        String[] meds = {"Paracetamol 500mg", "Amoxicillin 250mg", "Cetirizine 10mg", "Ibuprofen 400mg", "Pantoprazole 40mg"};

        for (int i = 0; i < Math.min(30, patients.size()); i++) {
            Patient p = patients.get(i);
            clinicalDao.getOrCreateMedicalRecord(p.getId(), p.getBloodGroup());
            if (i % 3 == 0) {
                clinicalDao.addAllergy(new Allergy(p.getId(), i % 2 == 0 ? "Penicillin" : "Dust Mites", "MODERATE", "Mild rash"));
            }
        }

        int consultCount = 0;
        int rxCount = 0;
        for (Appointment a : appointments) {
            if (a.getStatus() == AppointmentStatus.COMPLETED && consultCount < 55) {
                Consultation c = new Consultation();
                c.setAppointmentId(a.getDbId());
                c.setPatientId(a.getPatientDbId());
                c.setDoctorId(a.getDoctorDbId());
                c.setConsultationDate(a.getAppointmentDate());
                c.setSymptoms(a.getReason());
                c.setDiagnosis(diagnoses[consultCount % diagnoses.length]);
                c.setDoctorNotes("DEMONSTRATION DATA: Patient examined, vitals stable.");
                c.setTreatmentPlan("Rest, hydration, and follow-up if symptoms persist.");
                c.setFollowUpDate(a.getAppointmentDate().plusDays(14));
                Consultation savedCon = clinicalDao.saveConsultation(c);
                consultCount++;

                if (rxCount < 35) {
                    Prescription rx = new Prescription();
                    rx.setPatientId(a.getPatientDbId());
                    rx.setDoctorId(a.getDoctorDbId());
                    rx.setConsultationId(savedCon.getConsultationId());
                    rx.setPrescriptionDate(a.getAppointmentDate());
                    rx.setNotes("DEMONSTRATION DATA - Not for actual clinical use");
                    rx.setDemo(true);
                    rx.getItems().add(new PrescriptionItem(
                            meds[rxCount % meds.length], "1 tablet", "Twice daily", "5 days", "After meals"));
                    rx.getItems().add(new PrescriptionItem(
                            meds[(rxCount + 2) % meds.length], "1 tablet", "Once daily", "5 days", "Before breakfast"));
                    clinicalDao.savePrescription(rx);
                    rxCount++;
                }
            }
        }
    }

    private void seedBilling(List<Appointment> appointments, List<Patient> patients,
                             List<Doctor> doctors, int adminUserId) {
        BillingDao billingDao = new BillingDao(db);
        Map<Integer, Doctor> docMap = new HashMap<>();
        for (Doctor d : doctors) docMap.put(d.getId(), d);

        LocalDate today = LocalDate.now();
        List<Appointment> billable = new ArrayList<>();
        for (Appointment a : appointments) {
            if (!a.getAppointmentDate().isAfter(today)) {
                billable.add(a);
            }
        }
        int totalBillable = billable.size();
        int targetCount = Math.min(110, totalBillable);
        for (int invCount = 0; invCount < targetCount; invCount++) {
            int idx = (targetCount <= 1) ? 0 : (int) Math.round(invCount * (totalBillable - 1.0) / (targetCount - 1.0));
            Appointment a = billable.get(idx);
            Doctor doc = docMap.get(a.getDoctorDbId());
            BigDecimal fee = doc != null ? doc.getConsultationFee() : new BigDecimal("500.00");

            Invoice inv = new Invoice();
            inv.setPatientId(a.getPatientDbId());
            inv.setAppointmentId(a.getDbId());
            inv.setConsultationFee(fee);
            inv.setAdditionalCharges(invCount % 4 == 0 ? new BigDecimal("150.00") : BigDecimal.ZERO);
            inv.setDiscount(invCount % 5 == 0 ? new BigDecimal("50.00") : BigDecimal.ZERO);
            inv.setTaxRate(new BigDecimal("5.00"));
            Invoice saved = billingDao.saveInvoice(inv);

            LocalDate billDate = a.getAppointmentDate().isAfter(today) ? today : a.getAppointmentDate();
            Timestamp billTs = Timestamp.valueOf(billDate.atTime(10 + (invCount % 7), (invCount * 7) % 60));

            if (invCount % 5 != 0) {
                BigDecimal payAmt = (invCount % 7 == 0)
                        ? saved.getTotalAmount().divide(new BigDecimal("2"), 2, java.math.RoundingMode.HALF_UP)
                        : saved.getTotalAmount();
                PaymentMethod method = PaymentMethod.values()[invCount % PaymentMethod.values().length];
                Payment payment = billingDao.recordPaymentTransactional(saved.getInvoiceId(), payAmt, method,
                        "TXN-DEMO-" + (1000 + invCount), adminUserId);
                updatePaymentTimestamp(payment.getPaymentId(), billTs);
                if (invCount % 29 == 0) {
                    billingDao.refundInvoice(saved.getInvoiceId());
                }
            }
            updateInvoiceTimestamp(saved.getInvoiceId(), billTs);
        }
    }

    private void updateInvoiceTimestamp(int invoiceId, Timestamp ts) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE invoices SET issued_at = ? WHERE invoice_id = ?")) {
            ps.setTimestamp(1, ts);
            ps.setInt(2, invoiceId);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    private void updatePaymentTimestamp(int paymentId, Timestamp ts) {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE payments SET paid_at = ? WHERE payment_id = ?")) {
            ps.setTimestamp(1, ts);
            ps.setInt(2, paymentId);
            ps.executeUpdate();
        } catch (SQLException ignored) {}
    }

    /**
     * If an existing demo database has all seeded invoices (INV%) collapsed onto a single date,
     * backfills their timestamps to their linked appointment dates (capped at today) so
     * multi-day revenue charts reflect actual appointment history without touching user data.
     */
    private void alignUniformSeedInvoicesIfNeeded() {
        String checkSql = "SELECT COUNT(DISTINCT CAST(issued_at AS DATE)), COUNT(*) FROM invoices WHERE invoice_code LIKE 'INV%'";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(checkSql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next() && rs.getInt(1) <= 1 && rs.getInt(2) >= 50) {
                String fixInvoices = "UPDATE invoices i SET issued_at = ("
                        + "SELECT CASE WHEN a.appointment_date > CURRENT_DATE THEN CURRENT_TIMESTAMP "
                        + "ELSE CAST(a.appointment_date AS TIMESTAMP) END "
                        + "FROM appointments a WHERE a.appointment_id = i.appointment_id) "
                        + "WHERE i.invoice_code LIKE 'INV%' AND i.appointment_id IS NOT NULL";
                String fixPayments = "UPDATE payments p SET paid_at = ("
                        + "SELECT i.issued_at FROM invoices i WHERE i.invoice_id = p.invoice_id) "
                        + "WHERE p.reference_no LIKE 'TXN-DEMO-%'";
                try (Statement st = conn.createStatement()) {
                    st.executeUpdate(fixInvoices);
                    st.executeUpdate(fixPayments);
                }
            }
        } catch (SQLException e) {
            log.warn("Could not align seeded invoice dates: {}", e.getMessage());
        }
    }

    private void seedNotificationsAndAudits(int superAdminId, int adminId) {
        NotificationDao nDao = new NotificationDao(db);
        for (int i = 1; i <= 24; i++) {
            nDao.create(i % 2 == 0 ? adminId : null,
                    i % 3 == 0 ? "APPOINTMENT" : "SYSTEM",
                    "Demo Notification #" + i,
                    "Sample operational alert #" + i + " generated during demonstration setup.");
        }
        AuditLogDao aDao = new AuditLogDao(db);
        for (int i = 1; i <= 55; i++) {
            aDao.log(superAdminId, "superadmin", i % 2 == 0 ? "SEED_RECORD" : "SYSTEM_INIT",
                    "DEMO", "REC-" + i, "Initial demonstration audit entry #" + i);
        }
    }

    /**
     * Safely migrates existing Base64-encoded appointments from HAMS 1.0 appointments.txt
     * into the relational database without duplicating existing appointment_code rows.
     */
    public int migrateLegacyAppointments() {
        File legacyFile = locateLegacyFile();
        if (legacyFile == null || !legacyFile.exists()) return 0;

        PatientDao patDao = new PatientDao(db);
        DepartmentDao deptDao = new DepartmentDao(db);
        DoctorDao docDao = new DoctorDao(db);
        AppointmentDao apptDao = new AppointmentDao(db);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MM-yyyy");

        int migrated = 0;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(legacyFile), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] p = line.split("\\|", -1);
                if (p.length < 11) continue;
                try {
                    String apptCode = decode(p[0]);
                    if (apptDao.findByCode(apptCode) != null) continue;

                    String patName = decode(p[1]);
                    String patCode = decode(p[2]).toUpperCase();
                    int age = Integer.parseInt(decode(p[3]).trim());
                    String gender = decode(p[4]);
                    String phone = decode(p[5]);
                    String deptName = decode(p[6]);
                    String docName = decode(p[7]);
                    LocalDate date = LocalDate.parse(decode(p[8]), fmt);
                    String slot = decode(p[9]);
                    String reason = decode(p[10]);

                    Patient patient = patDao.findByCode(patCode);
                    if (patient == null) {
                        patient = new Patient(0, patCode, patName, null, age, gender, phone,
                                null, "Migrated from HAMS 1.0", null, "Unknown", LocalDate.now(), true);
                        patient = patDao.save(patient);
                    }
                    Department dept = deptDao.findByName(deptName);
                    if (dept == null) dept = deptDao.findAll(false).get(0);

                    Doctor doc = docDao.findByName(docName);
                    if (doc == null) doc = docDao.findAll(false).get(0);

                    Appointment a = new Appointment();
                    a.setAppointmentId(apptCode);
                    a.setPatientDbId(patient.getId());
                    a.setDoctorDbId(doc.getId());
                    a.setDepartmentDbId(dept.getDepartmentId());
                    a.setAppointmentDate(date);
                    a.setTimeSlot(slot);
                    a.setReason(reason);
                    a.setStatus(AppointmentStatus.BOOKED);
                    a.setNotes("Migrated from HAMS 1.0 appointments.txt");
                    apptDao.createTransactional(a, null);
                    migrated++;
                } catch (Exception ex) {
                    log.warn("Skipped legacy appointment row during migration: {}", ex.getMessage());
                }
            }
        } catch (IOException e) {
            log.warn("Could not read legacy appointments.txt: {}", e.getMessage());
        }
        if (migrated > 0) {
            log.info("Migrated {} legacy appointment(s) from {}", migrated, legacyFile.getAbsolutePath());
        }
        return migrated;
    }

    private File locateLegacyFile() {
        File direct = new File("appointments.txt");
        if (direct.exists()) return direct;
        return null;
    }

    private String decode(String s) {
        return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
    }
}
