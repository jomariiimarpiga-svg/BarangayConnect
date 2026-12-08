package com.barangayconnect.database;

import com.barangayconnect.model.ComplaintStatus;
import com.barangayconnect.model.PriorityLevel;
import com.barangayconnect.model.RequestStatus;
import com.barangayconnect.security.PasswordHasher;
import com.barangayconnect.service.ComplaintService;
import com.barangayconnect.service.ServiceRequestService;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Developer tool that writes {@code database/sample_data.sql} with synthetic
 * (fake) records for testing: residents, accounts, complaints and service requests.
 *
 * <p>A fixed random seed is used, so running it again produces the same names,
 * dates and statuses (only the BCrypt salts differ). All names are invented
 * combinations of common Filipino first and last names; no real data is used.</p>
 *
 * <p>Run from the project folder:
 * {@code java -cp target/BarangayConnect.jar com.barangayconnect.database.SampleDataGenerator}</p>
 */
public final class SampleDataGenerator {

    private static final long SEED = 20260101L;
    private static final int RESIDENTS = 600;
    private static final int RESIDENTS_WITH_ACCOUNTS = 40;
    private static final int COMPLAINTS = 800;
    private static final int REQUESTS = 900;

    /** Demo passwords documented in the README. */
    private static final String ADMIN_PASSWORD = "Admin@123";
    private static final String RESIDENT_PASSWORD = "Resident@123";

    private static final String[] MALE_NAMES = {
        "Juan", "Jose", "Pedro", "Mark", "John Paul", "Rafael", "Miguel", "Antonio", "Carlo", "Daniel",
        "Gabriel", "Paolo", "Ramon", "Joshua", "Vincent", "Emmanuel", "Christian", "Ronaldo", "Kevin", "Francis"};
    private static final String[] FEMALE_NAMES = {
        "Maria", "Ana", "Rosa", "Angelica", "Kristine", "Liza", "Camille", "Jasmine", "Patricia", "Nicole",
        "Andrea", "Bea", "Teresa", "Clarissa", "Joy", "Marites", "Shiela", "Lorna", "Rhea", "Ivy"};
    private static final String[] LAST_NAMES = {
        "Dela Cruz", "Santos", "Reyes", "Garcia", "Mendoza", "Torres", "Flores", "Gonzales", "Bautista",
        "Villanueva", "Ramos", "Aquino", "Castillo", "Rivera", "Navarro", "Mercado", "Aguilar", "Pascual",
        "Domingo", "Salazar", "Cruz", "Manalo", "Fernandez", "Lopez", "Soriano", "Valdez", "Ocampo",
        "Marquez", "Tolentino", "De Guzman"};
    private static final String[] MIDDLE_NAMES = {"Santos", "Reyes", "Lim", "Tan", "Perez", "Diaz", "Cortez", ""};
    private static final String[] STREETS = {
        "Mabini St.", "Rizal Ave.", "Bonifacio St.", "Luna St.", "Del Pilar St.", "Sampaguita St.",
        "Ilang-Ilang St.", "Narra St.", "Molave St.", "Acacia St."};
    private static final String[] CIVIL = {"Single", "Married", "Married", "Widowed", "Separated"};
    private static final String[] PURPOSES = {
        "Employment requirement", "School enrollment", "Bank account opening", "Scholarship application",
        "Medical assistance", "Business permit renewal", "Travel requirement", "Loan application",
        "Government ID application", "Proof of residency"};
    private static final String[][] SUBJECTS = {
        {"Loud videoke past midnight", "Barking dogs every night", "Construction noise on weekends"},
        {"Uncollected garbage for a week", "Illegal dumping near creek", "Overflowing trash bins"},
        {"Clogged drainage causing flooding", "Large pothole on main road", "Broken sidewalk"},
        {"Streetlight not working", "Flickering streetlight near school", "Dark corner needs lighting"},
        {"Boundary dispute with neighbor", "Neighbor's tree blocking pathway", "Shared wall damage"},
        {"Stray dogs chasing children", "Stray cats in market area", "Loose livestock on road"},
        {"Vehicles blocking driveway", "Tricycles parked on sidewalk", "Truck parked overnight"},
        {"No water supply for three days", "Leaking water pipe", "Low water pressure"},
        {"Suspicious persons at night", "Fallen electric wire", "Unsafe abandoned building"},
        {"Stray chickens in garden", "Graffiti on barangay hall wall", "Smoke from backyard burning"}};

    private final Random random = new Random(SEED);

    private SampleDataGenerator() {
    }

    public static void main(String[] args) throws IOException {
        Path output = Path.of(args.length > 0 ? args[0] : "database/sample_data.sql");
        new SampleDataGenerator().write(output);
        System.out.println("Sample data written to " + output.toAbsolutePath());
    }

    private void write(Path output) throws IOException {
        if (output.getParent() != null) {
            Files.createDirectories(output.getParent());
        }
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(output, StandardCharsets.UTF_8))) {
            out.println("-- =====================================================================");
            out.println("-- BarangayConnect synthetic sample data (generated by SampleDataGenerator)");
            out.println("-- " + RESIDENTS + " residents, " + COMPLAINTS + " complaints, " + REQUESTS + " service requests.");
            out.println("-- All people and addresses are fictional. Run AFTER schema.sql:");
            out.println("--     mysql -u root -p barangayconnect < database/sample_data.sql");
            out.println("-- Demo logins: admin / " + ADMIN_PASSWORD + "   resident1 .. resident"
                    + RESIDENTS_WITH_ACCOUNTS + " / " + RESIDENT_PASSWORD);
            out.println("-- =====================================================================");
            out.println();
            out.println("USE barangayconnect;");
            out.println("SET FOREIGN_KEY_CHECKS = 0;");
            out.println("TRUNCATE TABLE notifications;");
            out.println("TRUNCATE TABLE feedback;");
            out.println("TRUNCATE TABLE lost_found_reports;");
            out.println("TRUNCATE TABLE emergency_reports;");
            out.println("TRUNCATE TABLE appointments;");
            out.println("TRUNCATE TABLE attachments;");
            out.println("TRUNCATE TABLE audit_logs;");
            out.println("TRUNCATE TABLE service_requests;");
            out.println("TRUNCATE TABLE complaints;");
            out.println("TRUNCATE TABLE residents;");
            out.println("TRUNCATE TABLE users;");
            out.println("SET FOREIGN_KEY_CHECKS = 1;");
            out.println();
            List<ResidentRow> residents = generateResidents();
            writeUsers(out, residents);
            writeResidents(out, residents);
            writeComplaints(out);
            writeRequests(out);
            writeResidentSequence(out, residents.size());
        }
    }

    /** Moves the Resident ID counter past the generated residents so new IDs continue after them. */
    private void writeResidentSequence(PrintWriter out, int residentCount) {
        out.println();
        out.println("-- Next Resident ID continues after the sample residents (capacity 700)");
        out.printf("INSERT INTO id_sequences (name, next_value, max_value) VALUES ('RESIDENT', %d, 700) "
                + "ON DUPLICATE KEY UPDATE next_value = %d;%n", residentCount + 1, residentCount + 1);
    }

    /** One generated resident: the SQL row plus the name needed for the linked account. */
    private record ResidentRow(String displayName, String sqlValues) {
    }

    /**
     * Generates all residents first, so the account names for the first
     * residents are known before the users table is written (users must be
     * inserted first because residents reference them).
     */
    private List<ResidentRow> generateResidents() {
        List<ResidentRow> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        while (rows.size() < RESIDENTS) {
            // The first name is picked from the list that matches the gender.
            String gender = random.nextBoolean() ? "MALE" : "FEMALE";
            String[] names = gender.equals("MALE") ? MALE_NAMES : FEMALE_NAMES;
            String first = names[random.nextInt(names.length)];
            String last = LAST_NAMES[random.nextInt(LAST_NAMES.length)];
            String middle = MIDDLE_NAMES[random.nextInt(MIDDLE_NAMES.length)];
            // Adults born 1950-2006, since residents file their own requests and complaints.
            LocalDate birth = LocalDate.of(1950, 1, 1).plusDays(random.nextInt(365 * 57));
            String civil = CIVIL[random.nextInt(CIVIL.length)];
            String address = (random.nextInt(200) + 1) + " " + STREETS[random.nextInt(STREETS.length)]
                    + ", Purok " + (random.nextInt(7) + 1);
            String mobile = String.format("09%09d", random.nextInt(900_000_000) + 100_000_000);
            boolean hasEmail = random.nextInt(4) != 0;
            LocalDateTime created = LocalDateTime.of(2025, 1, 5, 9, 0)
                    .plusDays(random.nextInt(700)).plusMinutes(random.nextInt(30) * 17L);

            // The unique (first, last, birth date) constraint must hold; skip rare repeats.
            if (!seen.add(first + "|" + last + "|" + birth)) {
                continue;
            }
            int id = rows.size() + 1;
            boolean linked = id <= RESIDENTS_WITH_ACCOUNTS;
            if (linked) {
                created = LocalDateTime.of(2025, 1, 5, 9, 0);
            }
            boolean active = id % 50 != 0; // a few deactivated residents for testing
            String email = hasEmail
                    ? (first + "." + last).toLowerCase().replace(" ", "") + id + "@example.com" : null;
            String values = String.format("(%d, 'RES-%03d', %s, '%s', %s, '%s', '%s', '%s', '%s', '%s', '%s', %s, %s, '%s')",
                    id, id, linked ? String.valueOf(id + 1) : "NULL", sql(first),
                    middle.isEmpty() ? "NULL" : "'" + sql(middle) + "'", sql(last), birth, gender, civil,
                    sql(address), mobile, email == null ? "NULL" : "'" + email + "'",
                    active ? "TRUE" : "FALSE", timestamp(created));
            rows.add(new ResidentRow(first + " " + last, values));
        }
        return rows;
    }

    private void writeUsers(PrintWriter out, List<ResidentRow> residents) {
        out.println("-- Accounts (user 1 = Admin, users 2.." + (RESIDENTS_WITH_ACCOUNTS + 1) + " = Residents)");
        out.println("INSERT INTO users (id, username, password_hash, role, full_name, created_at) VALUES");
        out.printf("(1, 'admin', '%s', 'ADMIN', 'Barangay Secretary', '2025-01-02 08:00:00'),%n",
                PasswordHasher.hash(ADMIN_PASSWORD));
        // One hash for all demo residents keeps generation fast; real accounts each get their own salt.
        String residentHash = PasswordHasher.hash(RESIDENT_PASSWORD);
        for (int i = 1; i <= RESIDENTS_WITH_ACCOUNTS; i++) {
            out.printf("(%d, 'resident%d', '%s', 'RESIDENT', '%s', '2025-01-05 09:00:00')%s%n",
                    i + 1, i, residentHash, sql(residents.get(i - 1).displayName()),
                    i == RESIDENTS_WITH_ACCOUNTS ? ";" : ",");
        }
        out.println();
    }

    private void writeResidents(PrintWriter out, List<ResidentRow> residents) {
        out.println("-- Residents (the first " + RESIDENTS_WITH_ACCOUNTS + " are linked to resident accounts)");
        String insert = "INSERT INTO residents (id, resident_code, user_id, first_name, middle_name, last_name, "
                + "birth_date, gender, civil_status, address, contact_number, email, is_active, created_at) VALUES";
        // Insert in batches of 100 rows per statement to keep the file fast to import.
        for (int i = 0; i < residents.size(); i++) {
            if (i % 100 == 0) {
                out.println(insert);
            }
            boolean lastInBatch = i % 100 == 99 || i == residents.size() - 1;
            out.println(residents.get(i).sqlValues() + (lastInBatch ? ";" : ","));
        }
        out.println();
    }

    private void writeComplaints(PrintWriter out) {
        out.println("-- Complaints");
        List<String> categories = ComplaintService.CATEGORIES;
        for (int id = 1; id <= COMPLAINTS; id++) {
            int categoryIndex = random.nextInt(categories.size());
            String subject = SUBJECTS[categoryIndex][random.nextInt(3)];
            int residentId = pickResidentId();
            LocalDateTime submitted = LocalDateTime.of(2025, 2, 1, 7, 0)
                    .plusDays(random.nextInt(660)).plusHours(random.nextInt(11)).plusMinutes(random.nextInt(60));
            PriorityLevel priority = pickPriority();
            ComplaintStatus status = pickComplaintStatus(submitted);
            LocalDateTime resolved = status.isFinal() ? submitted.plusDays(1 + random.nextInt(20)) : null;
            String remarks = switch (status) {
                case RESOLVED -> "Inspected and resolved by barangay personnel.";
                case REJECTED -> "Outside barangay jurisdiction; referred to the proper office.";
                case IN_PROGRESS -> "Barangay team assigned.";
                default -> null;
            };
            out.printf("INSERT INTO complaints (id, complaint_code, resident_id, category, subject, description, "
                            + "location, incident_date, priority, status, admin_remarks, submitted_at, resolved_at) "
                            + "VALUES (%d, 'CMP-%06d', %d, '%s', '%s', '%s', '%s', '%s', '%s', '%s', %s, '%s', %s);%n",
                    id, id, residentId, sql(categories.get(categoryIndex)), sql(subject),
                    sql("Reported concern: " + subject.toLowerCase() + ". Requesting assistance from the barangay."),
                    sql(STREETS[random.nextInt(STREETS.length)] + ", Purok " + (1 + random.nextInt(7))),
                    submitted.toLocalDate().minusDays(random.nextInt(3)), priority.name(), status.name(),
                    remarks == null ? "NULL" : "'" + sql(remarks) + "'", timestamp(submitted),
                    resolved == null ? "NULL" : "'" + timestamp(resolved) + "'");
        }
        out.println();
    }

    private void writeRequests(PrintWriter out) {
        out.println("-- Service requests");
        List<String> types = List.of("Barangay Clearance", "Certificate of Residency", "Certificate of Indigency",
                "Barangay ID", "Business Clearance", "Certificate of Good Moral Character", "Other Service");
        for (int id = 1; id <= REQUESTS; id++) {
            int residentId = pickResidentId();
            LocalDateTime submitted = LocalDateTime.of(2025, 2, 1, 7, 0)
                    .plusDays(random.nextInt(660)).plusHours(random.nextInt(11)).plusMinutes(random.nextInt(60));
            RequestStatus status = pickRequestStatus(submitted);
            LocalDateTime completed = status.isFinal() ? submitted.plusDays(1 + random.nextInt(7)) : null;
            String remarks = switch (status) {
                case COMPLETED -> "Document released.";
                case REJECTED -> "Incomplete requirements.";
                default -> null;
            };
            out.printf("INSERT INTO service_requests (id, request_code, resident_id, request_type, purpose, details, "
                            + "status, admin_remarks, submitted_at, completed_at) "
                            + "VALUES (%d, 'SR-%06d', %d, '%s', '%s', NULL, '%s', %s, '%s', %s);%n",
                    id, id, residentId, sql(types.get(random.nextInt(types.size()))),
                    sql(PURPOSES[random.nextInt(PURPOSES.length)]), status.name(),
                    remarks == null ? "NULL" : "'" + remarks + "'", timestamp(submitted),
                    completed == null ? "NULL" : "'" + timestamp(completed) + "'");
        }
        out.println();
    }

    /**
     * About a quarter of submissions belong to the residents who have demo
     * accounts, so logging in as resident1..resident40 shows real history.
     */
    private int pickResidentId() {
        return random.nextInt(4) == 0 ? 1 + random.nextInt(RESIDENTS_WITH_ACCOUNTS) : 1 + random.nextInt(RESIDENTS);
    }

    /** Roughly 10% urgent, 20% high, 50% normal, 20% low. */
    private PriorityLevel pickPriority() {
        int roll = random.nextInt(100);
        if (roll < 10) {
            return PriorityLevel.URGENT;
        }
        if (roll < 30) {
            return PriorityLevel.HIGH;
        }
        return roll < 80 ? PriorityLevel.NORMAL : PriorityLevel.LOW;
    }

    /** Older complaints are more likely to be closed, like in a real office. */
    private ComplaintStatus pickComplaintStatus(LocalDateTime submitted) {
        boolean recent = submitted.isAfter(LocalDateTime.of(2026, 9, 1, 0, 0));
        int roll = random.nextInt(100);
        if (recent) {
            return roll < 40 ? ComplaintStatus.PENDING : roll < 65 ? ComplaintStatus.UNDER_REVIEW
                    : roll < 85 ? ComplaintStatus.IN_PROGRESS : ComplaintStatus.RESOLVED;
        }
        return roll < 75 ? ComplaintStatus.RESOLVED : roll < 85 ? ComplaintStatus.REJECTED
                : roll < 95 ? ComplaintStatus.IN_PROGRESS : ComplaintStatus.UNDER_REVIEW;
    }

    private RequestStatus pickRequestStatus(LocalDateTime submitted) {
        boolean recent = submitted.isAfter(LocalDateTime.of(2026, 10, 1, 0, 0));
        int roll = random.nextInt(100);
        if (recent) {
            return roll < 45 ? RequestStatus.PENDING : roll < 70 ? RequestStatus.UNDER_REVIEW
                    : roll < 85 ? RequestStatus.PROCESSING : RequestStatus.COMPLETED;
        }
        return roll < 85 ? RequestStatus.COMPLETED : RequestStatus.REJECTED;
    }

    private static String timestamp(LocalDateTime time) {
        return time.toLocalDate() + " " + time.toLocalTime().withNano(0);
    }

    /** Escapes single quotes for SQL string literals (e.g. O'Brien -> O''Brien). */
    private static String sql(String value) {
        return value.replace("'", "''");
    }
}
