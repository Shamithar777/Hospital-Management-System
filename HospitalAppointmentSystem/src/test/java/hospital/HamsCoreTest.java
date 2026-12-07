package hospital;

import hospital.dao.*;
import hospital.db.DataSeeder;
import hospital.db.DatabaseManager;
import hospital.model.*;
import hospital.model.enums.*;
import hospital.security.PasswordHasher;
import hospital.security.SessionManager;
import hospital.service.AnalyticsService;
import hospital.service.AppointmentService;
import hospital.service.AuthService;
import hospital.service.BillingService;
import hospital.service.ReportExportService;
import hospital.ui.ThemeManager;
import hospital.ui.components.StatusBadge;
import hospital.ui.theme.DesignTokens;
import org.junit.jupiter.api.*;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class HamsCoreTest {

    private static DatabaseManager db;

    @BeforeAll
    static void setupIsolatedTestDatabase() {
        db = DatabaseManager.initForTest("jdbc:h2:mem:hams_test_db;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        new DataSeeder(db).seedIfEmpty();
    }

    @AfterAll
    static void tearDown() {
        SessionManager.logout();
        if (db != null) db.shutdown();
    }

    @Test
    @Order(1)
    void testSeedDataPopulatedCorrectly() {
        assertTrue(new DepartmentDao(db).findAll(false).size() >= 12);
        assertTrue(new DoctorDao(db).findAll(false).size() >= 12);
        assertTrue(new PatientDao(db).findAll(false).size() >= 100);
        assertTrue(new AppointmentDao(db).findAll().size() >= 300);
    }

    @Test
    @Order(2)
    void testBCryptPasswordHashingAndVerification() {
        String hash = PasswordHasher.hash("secret123");
        assertNotEquals("secret123", hash);
        assertTrue(PasswordHasher.verify("secret123", hash));
        assertFalse(PasswordHasher.verify("wrong", hash));
    }

    @Test
    @Order(3)
    void testLoginAndRolePermissions() {
        AuthService auth = new AuthService(db);
        AuthService.AuthResult bad = auth.login("admin", "wrongpass");
        assertFalse(bad.isSuccess());

        AuthService.AuthResult ok = auth.login("admin", "admin123");
        assertTrue(ok.isSuccess());
        assertEquals(RoleType.ADMIN, ok.getUser().getRole());
        assertTrue(SessionManager.hasRole(RoleType.ADMIN, RoleType.SUPER_ADMIN));
        assertFalse(SessionManager.hasRole(RoleType.DOCTOR));
    }

    @Test
    @Order(4)
    void testFiveFailedLoginsTrigger30SecondLockout() {
        AuthService auth = new AuthService(db);
        for (int i = 0; i < 4; i++) {
            AuthService.AuthResult r = auth.login("reception2", "badpass");
            assertFalse(r.isSuccess());
            assertEquals(0, r.getLockoutSecondsRemaining());
        }
        AuthService.AuthResult fifth = auth.login("reception2", "badpass");
        assertFalse(fifth.isSuccess());
        assertTrue(fifth.getLockoutSecondsRemaining() > 0);
    }

    @Test
    @Order(5)
    void testPatientValidationAndAgeCalculation() {
        assertTrue(AppointmentService.isValidPatientCode("P101"));
        assertFalse(AppointmentService.isValidPatientCode("1234"));
        assertTrue(AppointmentService.isValidPhone("9876543210"));
        assertFalse(AppointmentService.isValidPhone("12345"));

        Patient p = new Patient(0, "P999", "Test Patient", LocalDate.now().minusYears(25), 0,
                "Female", "9876543210", "test@demo.com", "Addr", "9800000000", "O+", LocalDate.now(), true);
        assertEquals(25, p.getAge());
    }

    @Test
    @Order(6)
    void testAppointmentBookingAndDuplicateSlotPrevention() {
        AppointmentService svc = new AppointmentService(db);
        Patient pat = new PatientDao(db).findAll(true).get(0);
        Doctor doc = new DoctorDao(db).findAll(true).get(0);
        LocalDate futureDate = LocalDate.now().plusDays(3);
        if (futureDate.getDayOfWeek().getValue() == 7) futureDate = futureDate.plusDays(1);

        List<String> slots = svc.suggestAvailableSlots(doc.getId(), futureDate);
        assertFalse(slots.isEmpty());
        String slot = slots.get(0);

        Appointment a = new Appointment();
        a.setPatientDbId(pat.getId());
        a.setDoctorDbId(doc.getId());
        a.setDepartmentDbId(doc.getDepartmentId());
        a.setAppointmentDate(futureDate);
        a.setTimeSlot(slot);
        a.setReason("Unit test booking");

        Appointment booked = svc.bookAppointment(a, 1);
        assertNotNull(booked.getAppointmentId());
        assertEquals(AppointmentStatus.BOOKED, booked.getStatus());

        // Attempting duplicate booking on same doctor/date/slot must fail
        Appointment dup = new Appointment();
        dup.setPatientDbId(pat.getId());
        dup.setDoctorDbId(doc.getId());
        dup.setDepartmentDbId(doc.getDepartmentId());
        dup.setAppointmentDate(futureDate);
        dup.setTimeSlot(slot);
        assertThrows(IllegalStateException.class, () -> svc.bookAppointment(dup, 1));

        // Reschedule to another slot if available
        List<String> remaining = svc.suggestAvailableSlots(doc.getId(), futureDate);
        if (!remaining.isEmpty()) {
            Appointment resched = svc.rescheduleAppointment(booked.getAppointmentId(), doc.getId(),
                    doc.getDepartmentId(), futureDate, remaining.get(0), "Rescheduled test", 1);
            assertEquals(AppointmentStatus.RESCHEDULED, resched.getStatus());
        }

        // Cancel
        svc.cancelAppointment(booked.getAppointmentId(), "Test cancel", 1);
        Appointment cancelled = new AppointmentDao(db).findByCode(booked.getAppointmentId());
        assertEquals(AppointmentStatus.CANCELLED, cancelled.getStatus());
    }

    @Test
    @Order(7)
    void testDoctorLeaveBlocksBooking() {
        DoctorDao docDao = new DoctorDao(db);
        AppointmentService svc = new AppointmentService(db);
        Doctor doc = docDao.findAll(true).get(1);
        LocalDate leaveDate = LocalDate.now().plusDays(10);
        if (leaveDate.getDayOfWeek().getValue() == 7) leaveDate = leaveDate.plusDays(1);

        DoctorLeave leave = new DoctorLeave();
        leave.setDoctorId(doc.getId());
        leave.setStartDate(leaveDate);
        leave.setEndDate(leaveDate);
        leave.setReason("Conference");
        leave.setStatus(LeaveStatus.APPROVED);
        docDao.saveLeave(leave);

        assertFalse(svc.isSlotAvailable(doc.getId(), leaveDate, "09:00 AM", null));
    }

    @Test
    @Order(8)
    void testBillingCalculationsAndPayments() {
        BillingService billing = new BillingService(db);
        Patient pat = new PatientDao(db).findAll(true).get(0);

        Invoice inv = billing.createInvoice(pat.getId(), null,
                new BigDecimal("1000.00"), new BigDecimal("200.00"),
                new BigDecimal("100.00"), new BigDecimal("5.00"));
        // (1000 + 200 - 100) = 1100; 5% tax = 55; total = 1155.00
        assertEquals(new BigDecimal("1155.00"), inv.getTotalAmount());
        assertEquals(PaymentStatus.UNPAID, inv.getPaymentStatus());

        billing.recordPayment(inv.getInvoiceId(), new BigDecimal("500.00"), PaymentMethod.UPI, "UPI-1", 1);
        Invoice partial = new BillingDao(db).findById(inv.getInvoiceId());
        assertEquals(PaymentStatus.PARTIALLY_PAID, partial.getPaymentStatus());

        billing.recordPayment(inv.getInvoiceId(), new BigDecimal("655.00"), PaymentMethod.CARD, "CARD-2", 1);
        Invoice paid = new BillingDao(db).findById(inv.getInvoiceId());
        assertEquals(PaymentStatus.PAID, paid.getPaymentStatus());
    }

    @Test
    @Order(9)
    void testQueueTokenGeneration() {
        QueueDao qDao = new QueueDao(db);
        Patient pat = new PatientDao(db).findAll(true).get(0);
        Doctor doc = new DoctorDao(db).findAll(true).get(0);
        QueueToken t = new QueueToken();
        t.setTokenDate(LocalDate.now());
        t.setPatientId(pat.getId());
        t.setDoctorId(doc.getId());
        t.setDepartmentId(doc.getDepartmentId());
        t.setStatus(QueueStatus.WAITING);
        QueueToken saved = qDao.issueToken(t);
        assertTrue(saved.getTokenNumber().startsWith("T-"));
    }

    @Test
    @Order(10)
    void testAnalyticsTrendsAndForecast() {
        AnalyticsService svc = new AnalyticsService(db);
        AnalyticsService.DashboardStats stats = svc.getDashboardStats(null, null);
        assertTrue(stats.totalPatients >= 100);
        assertTrue(stats.totalAppointments >= 300);
        assertEquals(14, svc.getDailyTrends(14).size());
        assertEquals(14, svc.getDailyRevenueTrends(14).size());
        long nonZeroRevenueDays = svc.getDailyRevenueTrends(14).values().stream()
                .filter(v -> v != null && v.compareTo(BigDecimal.ZERO) > 0)
                .count();
        assertTrue(nonZeroRevenueDays >= 2, "Revenue should be distributed across multiple days, got " + nonZeroRevenueDays);
        assertEquals(14, svc.getPatientRegistrationTrends(14).size());

        AnalyticsService.ForecastResult fc = svc.computeDemandForecast();
        assertNotNull(fc.trendDirection);
        assertTrue(fc.confidencePercent >= 35.0 && fc.confidencePercent <= 92.0);
    }

    @Test
    @Order(11)
    void testReportExportsPdfExcelCsv() throws Exception {
        File tmpDir = Files.createTempDirectory("hams_reports").toFile();
        List<String> headers = Arrays.asList("ID", "Name", "Status");
        List<List<String>> rows = Arrays.asList(Arrays.asList("APT001", "Test Patient", "BOOKED"));

        File csv = ReportExportService.forFormat("CSV").exportTable("Test", "Sub", headers, rows, new File(tmpDir, "r.csv"));
        File xlsx = ReportExportService.forFormat("Excel").exportTable("Test", "Sub", headers, rows, new File(tmpDir, "r.xlsx"));
        File pdf = ReportExportService.forFormat("PDF").exportTable("Test", "Sub", headers, rows, new File(tmpDir, "r.pdf"));

        assertTrue(csv.exists() && csv.length() > 0);
        assertTrue(xlsx.exists() && xlsx.length() > 0);
        assertTrue(pdf.exists() && pdf.length() > 0);
    }

    @Test
    @Order(12)
    void testThemeTokensAndStatusTransitions() {
        ThemeManager.applyTheme(true);
        assertEquals(DesignTokens.DARK_BG_MAIN, DesignTokens.bgMain());
        ThemeManager.applyTheme(false);
        assertEquals(DesignTokens.LIGHT_BG_MAIN, DesignTokens.bgMain());
        ThemeManager.applyTheme(true);

        assertEquals(DesignTokens.SUCCESS, StatusBadge.resolveColor("COMPLETED"));
        assertEquals(DesignTokens.SUCCESS, StatusBadge.resolveColor("READ"));
        assertEquals(DesignTokens.WARNING, StatusBadge.resolveColor("UNREAD"));
        assertEquals(DesignTokens.DANGER, StatusBadge.resolveColor("CANCELLED"));
        assertFalse(AppointmentStatus.COMPLETED.canTransitionTo(AppointmentStatus.BOOKED));
        assertTrue(AppointmentStatus.BOOKED.canTransitionTo(AppointmentStatus.CHECKED_IN));
    }
}
