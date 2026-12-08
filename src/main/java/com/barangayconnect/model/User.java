package com.barangayconnect.model;

import java.time.LocalDateTime;

/**
 * A login account. Both Admins and Residents are users;
 * the {@link UserRole} decides what they may do.
 *
 * <p>Only the BCrypt hash of the password is stored, never the password itself.</p>
 */
public class User {

    private int id;
    private String username;
    private String passwordHash;
    private UserRole role;
    private String fullName;
    private boolean active = true;
    private boolean notifyAnnouncements = true;
    /** Appearance setting of this account (Light, Dark or System default). */
    private ThemePreference themePreference = ThemePreference.SYSTEM;
    private LocalDateTime lastLoginAt;
    private LocalDateTime createdAt;

    public User() {
    }

    public User(String username, String passwordHash, UserRole role, String fullName) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.fullName = fullName;
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean isResident() {
        return role == UserRole.RESIDENT;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(LocalDateTime lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return username + " (" + role + ")";
    }

    public boolean isNotifyAnnouncements() {
        return notifyAnnouncements;
    }

    public void setNotifyAnnouncements(boolean notifyAnnouncements) {
        this.notifyAnnouncements = notifyAnnouncements;
    }

    public ThemePreference getThemePreference() {
        return themePreference;
    }

    public void setThemePreference(ThemePreference themePreference) {
        this.themePreference = themePreference == null ? ThemePreference.SYSTEM : themePreference;
    }
}
