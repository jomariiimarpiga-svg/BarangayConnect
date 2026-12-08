package com.barangayconnect.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A community complaint filed by a resident (or by the Admin for a walk-in resident).
 *
 * <p>Open complaints are ordered by {@link PriorityLevel} in the complaint
 * priority queue so the most urgent concern is always handled first.</p>
 */
public class Complaint {

    private int id;
    private String complaintCode;
    private int residentId;
    private String residentCode;
    private String residentName;
    private String category;
    private String categoryOther;
    private boolean confidential;
    private Integer assignedAdminId;
    private String assignedAdminName;
    private String subject;
    private String description;
    private String location;
    private LocalDate incidentDate;
    private PriorityLevel priority = PriorityLevel.NORMAL;
    private ComplaintStatus status = ComplaintStatus.PENDING;
    private String adminRemarks;
    private LocalDateTime submittedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime updatedAt;

    /** An open complaint still needs action (it is not Resolved or Rejected). */
    public boolean isOpen() {
        return !status.isFinal();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getComplaintCode() {
        return complaintCode;
    }

    public void setComplaintCode(String complaintCode) {
        this.complaintCode = complaintCode;
    }

    public int getResidentId() {
        return residentId;
    }

    public void setResidentId(int residentId) {
        this.residentId = residentId;
    }

    public String getResidentCode() {
        return residentCode;
    }

    public void setResidentCode(String residentCode) {
        this.residentCode = residentCode;
    }

    public String getResidentName() {
        return residentName;
    }

    public void setResidentName(String residentName) {
        this.residentName = residentName;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public LocalDate getIncidentDate() {
        return incidentDate;
    }

    public void setIncidentDate(LocalDate incidentDate) {
        this.incidentDate = incidentDate;
    }

    public PriorityLevel getPriority() {
        return priority;
    }

    public void setPriority(PriorityLevel priority) {
        this.priority = priority;
    }

    public ComplaintStatus getStatus() {
        return status;
    }

    public void setStatus(ComplaintStatus status) {
        this.status = status;
    }

    public String getAdminRemarks() {
        return adminRemarks;
    }

    public void setAdminRemarks(String adminRemarks) {
        this.adminRemarks = adminRemarks;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public String toString() {
        return complaintCode + " [" + priority + "] " + subject;
    }

    public String getCategoryOther() {
        return categoryOther;
    }

    public void setCategoryOther(String categoryOther) {
        this.categoryOther = categoryOther;
    }

    public boolean isConfidential() {
        return confidential;
    }

    public void setConfidential(boolean confidential) {
        this.confidential = confidential;
    }

    public Integer getAssignedAdminId() {
        return assignedAdminId;
    }

    public void setAssignedAdminId(Integer assignedAdminId) {
        this.assignedAdminId = assignedAdminId;
    }

    public String getAssignedAdminName() {
        return assignedAdminName;
    }

    public void setAssignedAdminName(String assignedAdminName) {
        this.assignedAdminName = assignedAdminName;
    }

    /** The category to show: the text the resident typed when "Others" was chosen. */
    public String getDisplayCategory() {
        return categoryOther != null && !categoryOther.isBlank() ? "Others: " + categoryOther : category;
    }
}
