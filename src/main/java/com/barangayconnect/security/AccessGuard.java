package com.barangayconnect.security;

import com.barangayconnect.exception.AuthorizationException;
import com.barangayconnect.model.User;
import com.barangayconnect.model.UserRole;

/**
 * Role-based access checks used by every service method.
 *
 * <p>Hiding a button in the UI is not enough to protect data, so each
 * service operation calls one of these methods first. If the check fails,
 * an {@link AuthorizationException} stops the operation before any
 * database work is done.</p>
 */
public final class AccessGuard {

    private AccessGuard() {
    }

    /**
     * @param actor the user performing the action
     * @throws AuthorizationException if no active user is logged in
     */
    public static void requireLoggedIn(User actor) {
        if (actor == null || actor.getId() <= 0 || !actor.isActive()) {
            throw new AuthorizationException("Please log in to continue.");
        }
    }

    /**
     * @param actor the user performing the action
     * @throws AuthorizationException if the user is not an Admin
     */
    public static void requireAdmin(User actor) {
        requireRole(actor, UserRole.ADMIN);
    }

    /**
     * @param actor the user performing the action
     * @throws AuthorizationException if the user is not a Resident
     */
    public static void requireResident(User actor) {
        requireRole(actor, UserRole.RESIDENT);
    }

    /**
     * Allows Admins, or the Resident who owns the record.
     *
     * @param actor       the user performing the action
     * @param ownerUserId the user ID linked to the record (may be null)
     * @throws AuthorizationException if the actor is neither an Admin nor the owner
     */
    public static void requireOwnerOrAdmin(User actor, Integer ownerUserId) {
        requireLoggedIn(actor);
        if (actor.isAdmin()) {
            return;
        }
        if (ownerUserId == null || ownerUserId != actor.getId()) {
            throw new AuthorizationException("You can only access your own records.");
        }
    }

    private static void requireRole(User actor, UserRole role) {
        requireLoggedIn(actor);
        if (actor.getRole() != role) {
            throw new AuthorizationException("This action is only available to " + role + " accounts.");
        }
    }
}
