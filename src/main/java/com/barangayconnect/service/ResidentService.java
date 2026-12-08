package com.barangayconnect.service;

import com.barangayconnect.algorithms.sorting.MergeSort;
import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.ResidentDAO;
import com.barangayconnect.dao.UserDAO;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.datastructures.hashmap.CustomHashTable;
import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.security.PasswordHasher;
import com.barangayconnect.validation.InputValidator;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Handles resident-related business operations: adding, updating, searching,
 * deactivating and deleting resident records, and resident profile updates.
 *
 * <p><b>DSA integration:</b> residents are indexed in a {@link CustomHashTable}
 * keyed by resident code. When the Admin searches for an exact code such as
 * {@code RES-042}, the record is found in O(1) average time instead of
 * scanning the whole list. Lists are ordered with the custom {@link MergeSort}.</p>
 */
public class ResidentService {

    /**
     * Exact resident code format: RES-042 (three or more digits). Older five-digit
     * codes such as RES-00042 are still recognised when searching.
     */
    public static final Pattern RESIDENT_CODE = Pattern.compile("^RES-\\d{3,5}$");

    public static final List<String> GENDERS = List.of("MALE", "FEMALE", "OTHER");
    public static final List<String> CIVIL_STATUSES = List.of("Single", "Married", "Widowed", "Separated");
    /** The only purok values allowed (also enforced by a CHECK constraint in the database). */
    public static final List<String> PUROKS = List.of("Purok 1", "Purok 2", "Purok 3", "Purok 4", "Purok 5",
            "Purok 6", "Purok 7");

    /** Sort options offered on the Resident Management screen. */
    public enum SortOption {
        CODE("Resident ID", Comparator.comparing(Resident::getResidentCode)),
        // Residents who have not completed their profile (no name yet) are listed last.
        NAME("Name (A-Z)", Comparator.comparing(Resident::getLastName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(Resident::getFirstName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))),
        NEWEST("Newest first", Comparator.comparing(Resident::getId).reversed());

        private final String label;
        private final Comparator<Resident> comparator;

        SortOption(String label, Comparator<Resident> comparator) {
            this.label = label;
            this.comparator = comparator;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ConnectionProvider db;
    private final ResidentDAO residentDAO;
    private final UserDAO userDAO;
    private final AuditService audit;

    /** Hash table index: resident code -> resident. Loaded on first use. */
    private CustomHashTable<Resident> residentIndex;

    private AttachmentService attachments;

    public ResidentService(ConnectionProvider db, ResidentDAO residentDAO, UserDAO userDAO, AuditService audit) {
        this.db = db;
        this.residentDAO = residentDAO;
        this.userDAO = userDAO;
        this.audit = audit;
    }

    // ------------------------------------------------------------------
    // Hash table index
    // ------------------------------------------------------------------

    /**
     * Rebuilds the resident hash table from the database.
     * Each insert is O(1) on average, so building the index is O(n).
     */
    private synchronized CustomHashTable<Resident> rebuildIndex(List<Resident> residents) {
        CustomHashTable<Resident> index = new CustomHashTable<>();
        for (Resident resident : residents) {
            index.put(resident.getResidentCode(), resident);
        }
        residentIndex = index;
        return index;
    }

    private synchronized CustomHashTable<Resident> getIndex() {
        return residentIndex != null ? residentIndex : rebuildIndex(residentDAO.findAll());
    }

    /**
     * Admin only: exposes the resident index so the DSA demonstration screen can
     * show bucket and collision statistics. The table is rebuilt from the database first.
     *
     * @param actor the logged-in Admin
     * @return the current resident hash table
     */
    public CustomHashTable<Resident> getIndexForInspection(User actor) {
        AccessGuard.requireAdmin(actor);
        return rebuildIndex(residentDAO.findAll());
    }

    // ------------------------------------------------------------------
    // Admin operations
    // ------------------------------------------------------------------

    /** Admin only: all residents, sorted with Merge Sort. Also refreshes the hash index. */
    public List<Resident> listAll(User actor, SortOption sort) {
        AccessGuard.requireAdmin(actor);
        List<Resident> residents = residentDAO.findAll();
        rebuildIndex(residents);
        return sort(residents, sort);
    }

    /**
     * Admin only: searches residents.
     *
     * <p>If the text is an exact resident code, the hash table is used (O(1)
     * average). Otherwise a partial-text database search is performed.</p>
     *
     * @param actor the logged-in Admin
     * @param text  a resident code, a name or part of an address
     * @param sort  the order of the results
     * @return matching residents
     */
    public List<Resident> search(User actor, String text, SortOption sort) {
        AccessGuard.requireAdmin(actor);
        if (text == null || text.isBlank()) {
            return listAll(actor, sort);
        }
        String query = text.trim();
        if (RESIDENT_CODE.matcher(query.toUpperCase(Locale.ROOT)).matches()) {
            return findByCode(actor, query).map(List::of).orElse(List.of());
        }
        return sort(residentDAO.search(query), sort);
    }

    /**
     * Admin only: finds a resident by unique resident code using the hash table.
     *
     * <p>If the code is not in the table (for example, the resident was added
     * from another computer after the index was built), the database is checked
     * once and the result is added to the table.</p>
     *
     * @param actor the logged-in Admin
     * @param code  the resident code, for example RES-042
     * @return the resident, or empty if no resident has that code
     */
    public Optional<Resident> findByCode(User actor, String code) {
        AccessGuard.requireAdmin(actor);
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        String key = normalizeCode(code);
        CustomHashTable<Resident> index = getIndex();
        Resident cached = index.get(key);   // O(1) average-case lookup
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<Resident> fromDatabase = residentDAO.findByCode(key);
        fromDatabase.ifPresent(r -> index.put(r.getResidentCode(), r));
        return fromDatabase;
    }

    /**
     * Upper-cases a typed Resident ID and converts an old five-digit code
     * (RES-00042, used before the RES-001 format) to the current form (RES-042).
     */
    static String normalizeCode(String code) {
        String key = code.trim().toUpperCase(Locale.ROOT);
        if (key.matches("^RES-\\d{5}$")) {
            int number = Integer.parseInt(key.substring(4));
            if (number <= 999) {
                return ResidentDAO.formatResidentCode(number);
            }
        }
        return key;
    }

    /** Sorts residents with the custom Merge Sort. */
    public List<Resident> sort(List<Resident> residents, SortOption sort) {
        SortOption option = sort == null ? SortOption.CODE : sort;
        return MergeSort.sort(residents, option.comparator);
    }

    /**
     * Admin only: adds a resident record. A login account is created at the
     * same time if a username is given.
     *
     * @param actor    the logged-in Admin
     * @param input    the resident details
     * @param username optional username for a new Resident account (blank = no account)
     * @param password password for the new account (required if username is given)
     * @return the saved resident with its generated resident code
     */
    public Resident addResident(User actor, Resident input, String username, String password) {
        AccessGuard.requireAdmin(actor);
        Resident saved = createResident(input, username, password);
        audit.record(actor, AuditService.RESIDENT_CREATE, AuditService.RESIDENT, saved.getResidentCode(),
                "Added resident " + saved.getDisplayName()
                        + (saved.hasAccount() ? " with account '" + username.trim() + "'" : ""));
        return saved;
    }

    /**
     * Admin only: updates all editable details of a resident.
     * If the resident has an account, the account name is kept in sync in the same transaction.
     */
    public Resident updateResident(User actor, Resident input) {
        AccessGuard.requireAdmin(actor);
        Resident existing = requireResident(input.getId());
        Resident valid = validate(input, existing.getId());
        valid.setId(existing.getId());
        valid.setResidentCode(existing.getResidentCode());
        valid.setUserId(existing.getUserId());
        valid.setActive(existing.isActive());
        saveChanges(valid);
        audit.record(actor, AuditService.RESIDENT_UPDATE, AuditService.RESIDENT, valid.getResidentCode(),
                "Updated resident details of " + valid.getDisplayName());
        return valid;
    }

    /**
     * Admin only: activates or deactivates a resident. Deactivation also blocks
     * the linked account from logging in. Records are kept for history.
     */
    public void setActive(User actor, int residentId, boolean active) {
        AccessGuard.requireAdmin(actor);
        Resident resident = requireResident(residentId);
        db.inTransaction(conn -> {
            residentDAO.setActive(conn, residentId, active);
            if (resident.hasAccount()) {
                userDAO.setActive(conn, resident.getUserId(), active);
            }
            return null;
        });
        resident.setActive(active);
        getIndex().put(resident.getResidentCode(), resident);
        audit.record(actor, active ? AuditService.RESIDENT_ACTIVATE : AuditService.RESIDENT_DEACTIVATE,
                AuditService.RESIDENT, resident.getResidentCode(),
                (active ? "Activated " : "Deactivated ") + resident.getDisplayName());
    }

    /**
     * Admin only: permanently deletes a resident who has no complaints or
     * requests. Residents with submissions must be deactivated instead so
     * that history is preserved.
     */
    public void deleteResident(User actor, int residentId) {
        AccessGuard.requireAdmin(actor);
        Resident resident = requireResident(residentId);
        if (residentDAO.hasSubmissions(residentId)) {
            throw new ValidationException("This resident has complaints, requests, appointments or other "
                    + "submissions on record. Deactivate the resident instead of deleting.");
        }
        // Delete the resident first (it references the user), then the account.
        db.inTransaction(conn -> {
            residentDAO.delete(conn, residentId);
            if (resident.hasAccount()) {
                userDAO.delete(conn, resident.getUserId());
            }
            return null;
        });
        getIndex().remove(resident.getResidentCode());
        audit.record(actor, AuditService.RESIDENT_DELETE, AuditService.RESIDENT, resident.getResidentCode(),
                "Deleted resident " + resident.getDisplayName());
    }

    // ------------------------------------------------------------------
    // Resident (self-service) operations
    // ------------------------------------------------------------------

    /**
     * Returns the resident record of the logged-in Resident.
     *
     * @param actor the logged-in Resident
     * @return the resident profile
     */
    public Resident getOwnProfile(User actor) {
        AccessGuard.requireResident(actor);
        return residentDAO.findByUserId(actor.getId())
                .orElseThrow(() -> new ValidationException("No resident profile is linked to this account."));
    }

    /**
     * Lets a Resident update only the contact-related fields of their own profile.
     * Name, birth date and gender can only be corrected by the Admin.
     */
    public Resident updateOwnProfile(User actor, String address, String contactNumber,
                                     String email, String civilStatus) {
        Resident own = getOwnProfile(actor);
        own.setAddress(InputValidator.requireText(address, "Address", 200));
        own.setContactNumber(InputValidator.optionalMobile(contactNumber));
        own.setEmail(InputValidator.optionalEmail(email));
        own.setCivilStatus(requireCivilStatus(civilStatus));
        saveChanges(own);
        audit.record(actor, AuditService.RESIDENT_UPDATE, AuditService.RESIDENT, own.getResidentCode(),
                "Resident updated own contact details");
        return own;
    }

    /**
     * My Profile: the resident completes or updates their own personal information
     * (name, gender, birth date, contact details, nationality, address and purok).
     * The same validation as the Admin's resident form applies. System-controlled
     * fields (Resident ID, account, status) cannot be changed here.
     */
    public Resident saveOwnProfile(User actor, Resident input) {
        Resident own = getOwnProfile(actor);
        Resident valid = validate(input, own.getId());
        valid.setId(own.getId());
        valid.setResidentCode(own.getResidentCode());
        valid.setUserId(own.getUserId());
        valid.setActive(own.isActive());
        valid.setProfilePhotoId(own.getProfilePhotoId());
        valid.setCreatedAt(own.getCreatedAt());
        saveChanges(valid);
        audit.recordChange(actor, AuditService.PROFILE_UPDATE, AuditService.RESIDENT, valid.getResidentCode(),
                own.isProfileCompleted() ? "Complete" : "Incomplete", "Complete",
                own.isProfileCompleted() ? "Resident updated own profile" : "Resident completed own profile");
        actor.setFullName(valid.getDisplayName());
        return valid;
    }

    /** My Profile: uploads or replaces the resident's own profile picture (JPG, PNG or GIF, max 5 MB). */
    public Resident setOwnProfilePhoto(User actor, com.barangayconnect.model.PendingFile photo) {
        Resident own = getOwnProfile(actor);
        if (attachments == null) {
            throw new IllegalStateException("File storage is not available.");
        }
        attachments.validate(List.of(photo), true);
        int photoId = db.inTransaction(conn -> {
            int id = attachments.save(conn, AttachmentService.PROFILE, own.getId(), photo, actor);
            residentDAO.updateProfilePhoto(conn, own.getId(), id);
            return id;
        });
        own.setProfilePhotoId(photoId);
        audit.record(actor, AuditService.PROFILE_PHOTO, AuditService.RESIDENT, own.getResidentCode(),
                "Profile picture changed (" + photo.fileName() + ")");
        return own;
    }

    /** The bytes of a resident's profile picture (own picture, or any picture for the Admin), or null. */
    public byte[] getProfilePhoto(User actor, Resident resident) {
        if (resident.getProfilePhotoId() == null || attachments == null) {
            return null;
        }
        return attachments.open(actor, resident.getProfilePhotoId());
    }

    /** Admin: login accounts of residents (Resident Accounts page). */
    public List<com.barangayconnect.dao.UserDAO.ResidentAccount> listResidentAccounts(User actor, String text,
                                                                                    Boolean active) {
        AccessGuard.requireAdmin(actor);
        return userDAO.findResidentAccounts(text, active);
    }

    /** Admin: count of all resident records and of profiles not yet completed. */
    public int[] countRegisteredAndIncomplete(User actor) {
        AccessGuard.requireAdmin(actor);
        return residentDAO.countRegisteredAndIncomplete();
    }

    /** The resident record linked to an account, or null. */
    Resident findByUserId(int userId) {
        return residentDAO.findByUserId(userId).orElse(null);
    }

    /** Wired by AppContext (file storage is created after this service). */
    public void setAttachmentService(AttachmentService attachments) {
        this.attachments = attachments;
        // A resident may open only their own profile picture.
        attachments.registerResidentAccess(AttachmentService.PROFILE, (user, residentId) ->
                residentDAO.findByUserId(user.getId()).map(r -> r.getId() == residentId).orElse(false));
    }

    /**
     * Returns the database ID of the logged-in Resident's own record. Used by the
     * complaint and request services so a Resident can only see their own submissions.
     */
    int getOwnResidentId(User actor) {
        return getOwnProfile(actor).getId();
    }

    /**
     * True if the logged-in Resident has completed the profile. The UI checks this
     * before opening a complaint or request form (the services check it again on submit).
     */
    public boolean isOwnProfileComplete(User actor) {
        Resident own = getOwnProfile(actor);
        return own.isProfileCompleted() && own.hasName();
    }

    /** Message shown when a resident tries to submit something before completing the profile. */
    public static final String PROFILE_REQUIRED =
            "Please complete your profile (My Profile) before submitting complaints or requests.";

    /**
     * Like {@link #getOwnResidentId(User)}, but only for a resident whose profile is complete.
     * Complaints and requests need the resident's name and address, so a newly registered
     * resident must complete the profile first.
     */
    int getOwnCompletedResidentId(User actor) {
        Resident own = getOwnProfile(actor);
        if (!own.isProfileCompleted() || !own.hasName()) {
            throw new ValidationException(PROFILE_REQUIRED);
        }
        return own.getId();
    }

    /** Loads a resident by database ID for internal use by other services. */
    Resident requireResident(int residentId) {
        return residentDAO.findById(residentId)
                .orElseThrow(() -> new ValidationException("Resident record not found."));
    }

    // ------------------------------------------------------------------
    // Shared creation logic (used by Admin "Add resident" and self-registration)
    // ------------------------------------------------------------------

    /**
     * Validates and saves a new resident, optionally with a Resident login account.
     *
     * <p>The account and the resident record are inserted in one transaction, so
     * a failure never leaves an account without its resident record.</p>
     */
    Resident createResident(Resident input, String username, String password) {
        Resident valid = validate(input, 0);
        User account = null;
        if (username != null && !username.isBlank()) {
            account = buildAccount(username, password, valid.getDisplayName());
        }
        final User newAccount = account;
        db.inTransaction(conn -> {
            if (newAccount != null) {
                valid.setUserId(userDAO.insert(conn, newAccount));
            }
            return residentDAO.insert(conn, valid);
        });
        getIndex().put(valid.getResidentCode(), valid);
        return valid;
    }

    /**
     * Public self-registration: creates a Resident account with only a username and
     * password. The linked resident record receives its Resident ID (RES-001 .. RES-700)
     * immediately; personal details stay empty until the resident completes the profile.
     *
     * <p>The role is always {@link UserRole#RESIDENT}; Admin accounts can never be
     * created this way. The account and the resident record are saved in one
     * transaction together with the ID counter, so a failure leaves nothing behind.</p>
     *
     * @return the saved (incomplete) resident record with its Resident ID
     */
    Resident createAccountOnly(String username, String password) {
        String cleanUsername = InputValidator.requireUsername(username);
        // Until the resident enters a name, the account shows the username.
        User account = buildAccount(cleanUsername, password, cleanUsername);
        Resident record = new Resident();
        record.setCivilStatus("Single");
        record.setProfileCompleted(false);
        try {
            db.inTransaction(conn -> {
                record.setUserId(userDAO.insert(conn, account));
                return residentDAO.insert(conn, record);
            });
        } catch (com.barangayconnect.exception.DataAccessException e) {
            // Two people chose the same username at the same moment: the UNIQUE
            // constraint stopped the second one. Report it like any other duplicate.
            if (userDAO.usernameExists(cleanUsername)) {
                throw new ValidationException("The username '" + cleanUsername + "' is already taken.");
            }
            throw e;
        }
        getIndex().put(record.getResidentCode(), record);
        return record;
    }

    /** Validates a username and password and returns an unsaved Resident account. */
    private User buildAccount(String username, String password, String fullName) {
        String cleanUsername = InputValidator.requireUsername(username);
        InputValidator.requireStrongPassword(password);
        if (userDAO.usernameExists(cleanUsername)) {
            throw new ValidationException("The username '" + cleanUsername + "' is already taken.");
        }
        return new User(cleanUsername, PasswordHasher.hash(password), UserRole.RESIDENT, fullName);
    }

    /**
     * Checks all resident fields and returns a cleaned copy.
     *
     * @param input     the data typed by the user
     * @param excludeId ID of the record being edited (0 for a new record)
     */
    private Resident validate(Resident input, int excludeId) {
        Resident r = new Resident();
        r.setFirstName(InputValidator.requireName(input.getFirstName(), "First name"));
        String middle = InputValidator.optionalText(input.getMiddleName(), "Middle name", 50);
        r.setMiddleName(middle == null ? null : InputValidator.requireName(middle, "Middle name"));
        r.setLastName(InputValidator.requireName(input.getLastName(), "Last name"));
        r.setBirthDate(InputValidator.requireSelection(input.getBirthDate(), "birth date"));
        InputValidator.requireNotFuture(r.getBirthDate(), "Birth date");
        if (r.getBirthDate().isBefore(java.time.LocalDate.of(1900, 1, 1))) {
            throw new ValidationException("Birth date is not valid.");
        }
        String gender = InputValidator.requireSelection(input.getGender(), "gender");
        if (!GENDERS.contains(gender)) {
            throw new ValidationException("Please select a valid gender.");
        }
        r.setGender(gender);
        r.setCivilStatus(requireCivilStatus(input.getCivilStatus()));
        r.setAddress(InputValidator.requireText(input.getAddress(), "Address", 200));
        r.setContactNumber(InputValidator.optionalMobile(input.getContactNumber()));
        r.setEmail(InputValidator.optionalEmail(input.getEmail()));
        String nationality = InputValidator.requireText(input.getNationality(), "Nationality", 50);
        if (!nationality.matches("^[\\p{L} .'-]+$")) {
            throw new ValidationException("Nationality may only contain letters.");
        }
        r.setNationality(nationality);
        if (input.getPurok() == null || !PUROKS.contains(input.getPurok())) {
            throw new ValidationException("Please select a purok (Purok 1 to Purok 7).");
        }
        r.setPurok(input.getPurok());
        // All required personal details are present, so the profile is complete.
        r.setProfileCompleted(true);

        // Prevent duplicate resident records before saving.
        if (residentDAO.personExists(r.getFirstName(), r.getLastName(), r.getBirthDate(), excludeId)) {
            throw new ValidationException("A resident named " + r.getDisplayName()
                    + " with the same birth date is already registered.");
        }
        return r;
    }

    private static String requireCivilStatus(String civilStatus) {
        if (civilStatus == null || !CIVIL_STATUSES.contains(civilStatus)) {
            throw new ValidationException("Please select a valid civil status.");
        }
        return civilStatus;
    }

    private void saveChanges(Resident resident) {
        db.inTransaction(conn -> {
            residentDAO.update(conn, resident);
            if (resident.hasAccount()) {
                userDAO.updateFullName(conn, resident.getUserId(), resident.getDisplayName());
            }
            return null;
        });
        getIndex().put(resident.getResidentCode(), resident);
    }

    /**
     * Admin or the owning Resident: loads one resident record.
     *
     * @throws AuthorizationException if a Resident asks for someone else's record
     */
    public Resident getById(User actor, int residentId) {
        Resident resident = requireResident(residentId);
        AccessGuard.requireOwnerOrAdmin(actor, resident.getUserId());
        return resident;
    }
}
