package hospital;

import java.io.*;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AppointmentManager {
    public static final Map<String, String[]> DOCTORS = new LinkedHashMap<>();
    public static final String[] SLOTS = {
        "09:00 AM", "10:00 AM", "11:00 AM", "12:00 PM",
        "02:00 PM", "03:00 PM", "04:00 PM"
    };

    static {
        DOCTORS.put("General Medicine", new String[]{"Dr. Anita Rao", "Dr. Suresh Kumar"});
        DOCTORS.put("Cardiology", new String[]{"Dr. Ramesh Iyer", "Dr. Meera Nair"});
        DOCTORS.put("Orthopedics", new String[]{"Dr. Vikram Shetty", "Dr. Kavya Reddy"});
        DOCTORS.put("Pediatrics", new String[]{"Dr. Sunita Joshi", "Dr. Arjun Das"});
        DOCTORS.put("Dermatology", new String[]{"Dr. Pooja Menon"});
        DOCTORS.put("ENT", new String[]{"Dr. Farhan Ali", "Dr. Lata Hegde"});
    }

    private static AppointmentManager instance;

    private final ArrayList<Appointment> appointments = new ArrayList<>();
    private final File dataFile;
    private String lastError = null;

    private AppointmentManager() {
        this.dataFile = resolveDataFile();
        loadAppointments();
    }

    public static synchronized AppointmentManager getInstance() {
        if (instance == null) {
            instance = new AppointmentManager();
        }
        return instance;
    }

    private File resolveDataFile() {
        try {
            File codeLocation = new File(
                    AppointmentManager.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File baseDir = codeLocation.isDirectory() ? codeLocation.getParentFile() : codeLocation.getParentFile();
            if (baseDir != null && baseDir.exists()) {
                return new File(baseDir, "appointments.txt");
            }
        } catch (URISyntaxException | SecurityException ignored) {
        }
        return new File("appointments.txt");
    }

    public String getLastError() {
        return lastError;
    }

    public String getDataFilePath() {
        return dataFile.getAbsolutePath();
    }

    // true if the doctor already has an appointment at that date and slot
    public boolean isSlotBooked(String doctor, String date, String slot, String ignoreId) {
        for (Appointment a : appointments) {
            if (a.getDoctor().equals(doctor) && a.getDate().equals(date)
                    && a.getTimeSlot().equals(slot)
                    && !a.getAppointmentId().equals(ignoreId)) {
                return true;
            }
        }
        return false;
    }

    public String nextId() {
        int max = 0;
        for (Appointment a : appointments) {
            String id = a.getAppointmentId();
            if (id != null && id.startsWith("APT") && id.length() > 3) {
                try {
                    int n = Integer.parseInt(id.substring(3));
                    if (n > max) max = n;
                } catch (NumberFormatException ignored) {
                    // Skip malformed IDs instead of crashing
                }
            }
        }
        return String.format("APT%03d", max + 1);
    }

    public boolean addAppointment(Appointment appointment) {
        appointments.add(appointment);
        if (!saveAppointments()) {
            appointments.remove(appointment);
            return false;
        }
        return true;
    }

    public ArrayList<Appointment> getAppointments() {
        return new ArrayList<>(appointments);
    }

    public Appointment findById(String id) {
        if (id == null) return null;
        for (Appointment a : appointments) {
            if (a.getAppointmentId().equalsIgnoreCase(id.trim())) return a;
        }
        return null;
    }

    public List<Appointment> findAllByPatientId(String patientId) {
        List<Appointment> matches = new ArrayList<>();
        if (patientId == null) return matches;
        String target = patientId.trim();
        for (Appointment a : appointments) {
            if (a.getPatientId().equalsIgnoreCase(target)) {
                matches.add(a);
            }
        }
        return matches;
    }

    public List<Appointment> search(String query) {
        List<Appointment> matches = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) {
            return getAppointments();
        }
        String q = query.trim().toLowerCase();
        for (Appointment a : appointments) {
            if (a.getAppointmentId().toLowerCase().contains(q)
                    || a.getPatientId().toLowerCase().contains(q)
                    || a.getPatientName().toLowerCase().contains(q)
                    || a.getPhone().toLowerCase().contains(q)
                    || a.getDoctor().toLowerCase().contains(q)
                    || a.getDepartment().toLowerCase().contains(q)) {
                matches.add(a);
            }
        }
        return matches;
    }

    public boolean updateAppointment(Appointment updated) {
        for (int i = 0; i < appointments.size(); i++) {
            if (appointments.get(i).getAppointmentId().equals(updated.getAppointmentId())) {
                Appointment previous = appointments.get(i);
                appointments.set(i, updated);
                if (!saveAppointments()) {
                    appointments.set(i, previous);
                    return false;
                }
                return true;
            }
        }
        return false;
    }

    public boolean deleteAppointment(String id) {
        for (int i = 0; i < appointments.size(); i++) {
            if (appointments.get(i).getAppointmentId().equals(id)) {
                Appointment removed = appointments.remove(i);
                if (!saveAppointments()) {
                    appointments.add(i, removed);
                    return false;
                }
                return true;
            }
        }
        return false;
    }

    private String encode(String s) {
        return Base64.getEncoder().encodeToString((s == null ? "" : s).getBytes(StandardCharsets.UTF_8));
    }

    private String decode(String s) {
        return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
    }

    private boolean saveAppointments() {
        lastError = null;
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(dataFile), StandardCharsets.UTF_8))) {
            for (Appointment a : appointments) {
                String[] parts = {
                    a.getAppointmentId(), a.getPatientName(), a.getPatientId(),
                    String.valueOf(a.getAge()), a.getGender(), a.getPhone(),
                    a.getDepartment(), a.getDoctor(), a.getDate(),
                    a.getTimeSlot(), a.getReason()
                };
                StringBuilder line = new StringBuilder();
                for (int i = 0; i < parts.length; i++) {
                    if (i > 0) line.append("|");
                    line.append(encode(parts[i]));
                }
                writer.write(line.toString());
                writer.newLine();
            }
            return true;
        } catch (IOException e) {
            lastError = "Could not save appointments to " + dataFile.getAbsolutePath() + ": " + e.getMessage();
            return false;
        }
    }

    private void loadAppointments() {
        if (!dataFile.exists()) return;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(dataFile), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] p = line.split("\\|", -1);
                if (p.length < 11) continue;
                try {
                    int age = Integer.parseInt(decode(p[3]).trim());
                    appointments.add(new Appointment(
                        decode(p[0]), decode(p[1]), decode(p[2]),
                        age, decode(p[4]), decode(p[5]), decode(p[6]),
                        decode(p[7]), decode(p[8]), decode(p[9]), decode(p[10])
                    ));
                } catch (IllegalArgumentException ignored) {
                    // Skip corrupted row
                }
            }
        } catch (IOException e) {
            lastError = "Could not read appointments from " + dataFile.getAbsolutePath() + ": " + e.getMessage();
        }
    }
}
