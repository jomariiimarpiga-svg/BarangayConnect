package com.barangayconnect.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;

/**
 * A barangay resident record.
 *
 * <p>{@code residentCode} (for example {@code RES-042}) is the unique public
 * identifier used for searching. It is the key of the resident hash table.
 * {@code userId} links the record to a login account; it is {@code null}
 * for walk-in residents that were added by the Admin without an account.</p>
 *
 * <p>A resident who registered with only a username and password has no
 * personal details yet: {@code profileCompleted} is {@code false} and the
 * name fields are {@code null} until the resident completes the profile.</p>
 */
public class Resident {

    private int id;
    private String residentCode;
    private Integer userId;
    private String firstName;
    private String middleName;
    private String lastName;
    private LocalDate birthDate;
    private String gender;
    private String civilStatus;
    private String address;
    private String contactNumber;
    private String email;
    private String nationality;
    private String purok;
    private Integer profilePhotoId;
    private boolean profileCompleted = true;
    private boolean active = true;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** Shown instead of a name while a newly registered resident has not completed the profile. */
    public static final String INCOMPLETE_NAME = "(Profile incomplete)";

    /** True when the resident has not yet entered a first and last name. */
    public boolean hasName() {
        return firstName != null && !firstName.isBlank() && lastName != null && !lastName.isBlank();
    }

    /** Full name in "Last, First Middle" format, used in tables and reports. */
    public String getFullName() {
        if (!hasName()) {
            return INCOMPLETE_NAME;
        }
        StringBuilder name = new StringBuilder(lastName).append(", ").append(firstName);
        if (middleName != null && !middleName.isBlank()) {
            name.append(' ').append(middleName);
        }
        return name.toString();
    }

    /** Name in natural "First Last" order, used for greetings and user accounts. */
    public String getDisplayName() {
        if (!hasName()) {
            return INCOMPLETE_NAME;
        }
        return firstName + " " + lastName;
    }

    public int getAge() {
        return birthDate == null ? 0 : Period.between(birthDate, LocalDate.now()).getYears();
    }

    public boolean hasAccount() {
        return userId != null;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getResidentCode() {
        return residentCode;
    }

    public void setResidentCode(String residentCode) {
        this.residentCode = residentCode;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getMiddleName() {
        return middleName;
    }

    public void setMiddleName(String middleName) {
        this.middleName = middleName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getCivilStatus() {
        return civilStatus;
    }

    public void setCivilStatus(String civilStatus) {
        this.civilStatus = civilStatus;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isProfileCompleted() {
        return profileCompleted;
    }

    public void setProfileCompleted(boolean profileCompleted) {
        this.profileCompleted = profileCompleted;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public String toString() {
        return residentCode + " - " + getFullName();
    }

    public String getNationality() {
        return nationality;
    }

    public void setNationality(String nationality) {
        this.nationality = nationality;
    }

    public String getPurok() {
        return purok;
    }

    public void setPurok(String purok) {
        this.purok = purok;
    }

    public Integer getProfilePhotoId() {
        return profilePhotoId;
    }

    public void setProfilePhotoId(Integer profilePhotoId) {
        this.profilePhotoId = profilePhotoId;
    }
}
