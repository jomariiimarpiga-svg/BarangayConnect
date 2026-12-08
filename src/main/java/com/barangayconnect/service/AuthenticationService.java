package com.barangayconnect.service;

import com.barangayconnect.audit.AuditService;
import com.barangayconnect.dao.UserDAO;
import com.barangayconnect.exception.ValidationException;
import com.barangayconnect.model.Resident;
import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;
import com.barangayconnect.security.AccessGuard;
import com.barangayconnect.security.PasswordHasher;
import com.barangayconnect.validation.InputValidator;

import java.util.Optional;

/**
 * Handles login, logout, resident self-registration and password changes.
 */
public class AuthenticationService {

    /**
     * Same message for "unknown username" and "wrong password", so an attacker
     * cannot use the login screen to discover which usernames exist.
     */
    static final String INVALID_LOGIN = "Invalid username or password.";

    private final UserDAO userDAO;
    private final ResidentService residentService;
    private final AuditService audit;

    public AuthenticationService(UserDAO userDAO, ResidentService residentService, AuditService audit) {
        this.userDAO = userDAO;
        this.residentService = residentService;
        this.audit = audit;
    }

    /**
     * Verifies a username and password.
     *
     * @param username the typed username
     * @param password the typed password
     * @return the authenticated user (Admin or Resident)
     * @throws ValidationException if the credentials are wrong or the account is deactivated
     */
    public User login(String username, String password) {
        return login(username, password, null);
    }

    /**
     * Verifies a username and password for the login form the user chose
     * (Admin or Resident) on the Login Page.
     *
     * <p>If the password is correct but the account has the other role, the login
     * is refused and nothing is recorded as a successful login, so an Admin account
     * can only be used through "Admin" and a Resident account only through "Resident".</p>
     *
     * @param username     the typed username
     * @param password     the typed password
     * @param expectedRole the role chosen on the Login Page, or {@code null} to accept either role
     * @return the authenticated user
     * @throws ValidationException if the credentials are wrong, the role does not match,
     *                             or the account is deactivated
     */
    public User login(String username, String password, UserRole expectedRole) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new ValidationException("Please enter your username and password.");
        }
        String cleanUsername = username.trim();
        Optional<User> found = userDAO.findByUsername(cleanUsername);

        if (found.isEmpty() || !PasswordHasher.matches(password, found.get().getPasswordHash())) {
            audit.record(null, cleanUsername, AuditService.LOGIN_FAILED, AuditService.USER, null,
                    "Failed login attempt");
            throw new ValidationException(INVALID_LOGIN);
        }

        User user = found.get();
        // Checked after the password, so the role of an account is only revealed to its real owner.
        if (expectedRole != null && user.getRole() != expectedRole) {
            audit.record(null, cleanUsername, AuditService.LOGIN_FAILED, AuditService.USER, null,
                    "Login refused: " + user.getRole() + " account used on the " + expectedRole + " login form");
            throw new ValidationException(expectedRole == UserRole.ADMIN
                    ? "This is not an Admin account. Please go back and choose Resident."
                    : "This is not a Resident account. Please go back and choose Admin.");
        }
        // Checked after the password so a deactivated account is only revealed to its real owner.
        if (!user.isActive()) {
            throw new ValidationException("This account is deactivated. Please contact the barangay office.");
        }
        userDAO.updateLastLogin(user.getId());
        audit.record(user, AuditService.LOGIN, AuditService.USER, user.getUsername(),
                user.getRole() + " logged in");
        return user;
    }

    /** Records the logout in the audit trail. */
    public void logout(User user) {
        if (user != null) {
            audit.record(user, AuditService.LOGOUT, AuditService.USER, user.getUsername(),
                    user.getRole() + " logged out");
        }
    }

    /**
     * Registers a new Resident account together with the resident record.
     *
     * @param details         the personal details of the resident
     * @param username        the chosen username
     * @param password        the chosen password
     * @param confirmPassword the password typed a second time
     * @return the saved resident with its new resident code
     */
    public Resident registerResident(Resident details, String username, String password, String confirmPassword) {
        if (username == null || username.isBlank()) {
            throw new ValidationException("Username is required.");
        }
        if (password == null || !password.equals(confirmPassword)) {
            throw new ValidationException("The passwords do not match.");
        }
        Resident saved = residentService.createResident(details, username, password);
        audit.record(null, username.trim(), AuditService.REGISTER, AuditService.RESIDENT,
                saved.getResidentCode(), "New resident account registered: " + saved.getDisplayName());
        return saved;
    }

    /**
     * "Create Your Account": registers a new Resident account with only a username and
     * password. Personal details are completed later in My Profile.
     *
     * <p>The new account always has the Resident role. Admin accounts can never be
     * registered from the Login Page. A unique Resident ID (RES-001 .. RES-700) is
     * assigned immediately; registration is refused once all 700 IDs are used.</p>
     *
     * @param username        the chosen username
     * @param password        the chosen password
     * @param confirmPassword the password typed a second time
     * @return the new resident record (profile not yet completed) with its Resident ID
     */
    public Resident registerAccount(String username, String password, String confirmPassword) {
        if (username == null || username.isBlank()) {
            throw new ValidationException("Username is required.");
        }
        if (password == null || password.isEmpty()) {
            throw new ValidationException("Password is required.");
        }
        if (confirmPassword == null || confirmPassword.isEmpty()) {
            throw new ValidationException("Please confirm your password.");
        }
        if (!password.equals(confirmPassword)) {
            throw new ValidationException("The passwords do not match.");
        }
        Resident saved = residentService.createAccountOnly(username, password);
        audit.record(null, username.trim(), AuditService.REGISTER, AuditService.RESIDENT,
                saved.getResidentCode(), "New resident account registered (profile not yet completed)");
        return saved;
    }

    /**
     * Changes the password of the logged-in user after checking the current one.
     */
    public void changePassword(User actor, String currentPassword, String newPassword, String confirmPassword) {
        AccessGuard.requireLoggedIn(actor);
        User stored = userDAO.findById(actor.getId())
                .orElseThrow(() -> new ValidationException("Account not found."));
        if (!PasswordHasher.matches(currentPassword, stored.getPasswordHash())) {
            throw new ValidationException("Your current password is incorrect.");
        }
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            throw new ValidationException("The new passwords do not match.");
        }
        if (newPassword.equals(currentPassword)) {
            throw new ValidationException("The new password must be different from the current password.");
        }
        InputValidator.requireStrongPassword(newPassword);
        userDAO.updatePasswordHash(actor.getId(), PasswordHasher.hash(newPassword));
        audit.record(actor, AuditService.PASSWORD_CHANGE, AuditService.USER, actor.getUsername(),
                "Password changed");
    }

    /**
     * Admin only: changes the display name of the Admin's own account.
     * (A Resident's name comes from the resident record and is managed by the Admin.)
     */
    public void updateAdminName(User actor, String fullName) {
        AccessGuard.requireAdmin(actor);
        String clean = InputValidator.requireText(fullName, "Full name", 120);
        userDAO.updateFullName(actor.getId(), clean);
        actor.setFullName(clean);
        audit.record(actor, AuditService.ACCOUNT_UPDATE, AuditService.USER, actor.getUsername(),
                "Admin account name updated");
    }

    // ------------------------------------------------------------------
    // Account Settings and Admin account management
    // ------------------------------------------------------------------

    /**
     * The current account details from the database (for Account Information).
     * {@code lastLoginAt} of the session user is the login before this session.
     */
    public User getAccount(User actor) {
        com.barangayconnect.security.AccessGuard.requireLoggedIn(actor);
        return userDAO.findById(actor.getId())
                .orElseThrow(() -> new ValidationException("This account no longer exists."));
    }

    /** Account Settings: turns announcement and event notifications on or off for one's own account. */
    public void setNotifyAnnouncements(User actor, boolean notify) {
        com.barangayconnect.security.AccessGuard.requireLoggedIn(actor);
        userDAO.updateNotifyAnnouncements(actor.getId(), notify);
        actor.setNotifyAnnouncements(notify);
        audit.recordChange(actor, AuditService.SETTINGS_UPDATE, AuditService.USER, actor.getUsername(),
                !notify, notify, "Announcement and event notifications " + (notify ? "on" : "off"));
    }

    /**
     * Account Settings: saves the Appearance setting of one's own account. Each account has
     * its own value, so an Admin and a Resident using the same computer keep their own theme.
     */
    public void setThemePreference(User actor, com.barangayconnect.model.ThemePreference preference) {
        com.barangayconnect.security.AccessGuard.requireLoggedIn(actor);
        if (preference == null) {
            throw new ValidationException("Choose Light, Dark or System default.");
        }
        userDAO.updateThemePreference(actor.getId(), preference);
        actor.setThemePreference(preference);
    }

    /**
     * Admin: sets a new temporary password for a Resident account (for a resident who forgot theirs).
     * Admin accounts cannot be reset here.
     */
    public void resetResidentPassword(User actor, int userId, String newPassword, String confirmPassword) {
        com.barangayconnect.security.AccessGuard.requireAdmin(actor);
        User target = userDAO.findById(userId).orElseThrow(() -> new ValidationException("Account not found."));
        if (target.getRole() != UserRole.RESIDENT) {
            throw new ValidationException("Only Resident account passwords can be reset here.");
        }
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            throw new ValidationException("The passwords do not match.");
        }
        com.barangayconnect.validation.InputValidator.requireStrongPassword(newPassword);
        userDAO.updatePasswordHash(userId, com.barangayconnect.security.PasswordHasher.hash(newPassword));
        audit.record(actor, AuditService.PASSWORD_RESET, AuditService.USER, target.getUsername(),
                "Admin set a new password for resident account '" + target.getUsername() + "'");
    }

    /** Admin: activates or deactivates a Resident login account (and its resident record). */
    public void setResidentAccountActive(User actor, int userId, boolean active) {
        com.barangayconnect.security.AccessGuard.requireAdmin(actor);
        User target = userDAO.findById(userId).orElseThrow(() -> new ValidationException("Account not found."));
        if (target.getRole() != UserRole.RESIDENT) {
            throw new ValidationException("Only Resident accounts can be changed here.");
        }
        Resident resident = residentService.findByUserId(userId);
        if (resident != null) {
            residentService.setActive(actor, resident.getId(), active);
        } else {
            userDAO.setActive(userId, active);
        }
        audit.recordChange(actor, AuditService.ACCOUNT_STATUS, AuditService.USER, target.getUsername(),
                target.isActive() ? "Active" : "Inactive", active ? "Active" : "Inactive",
                "Resident account " + (active ? "activated" : "deactivated"));
    }
}
