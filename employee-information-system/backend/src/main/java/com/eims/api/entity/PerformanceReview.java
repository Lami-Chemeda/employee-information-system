package com.eims.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "performance_review")
public class PerformanceReview {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Integer employeeId;

    @Column(name = "reviewer_employee_id")
    private Integer reviewerEmployeeId;

    @Column(name = "review_period", nullable = false, length = 32)
    private String reviewPeriod;

    @Column(nullable = false)
    private int rating;

    @Column(name = "quality_score", nullable = false)
    private int qualityScore = 3;

    @Column(name = "productivity_score", nullable = false)
    private int productivityScore = 3;

    @Column(name = "teamwork_score", nullable = false)
    private int teamworkScore = 3;

    @Column(name = "communication_score", nullable = false)
    private int communicationScore = 3;

    @Column(name = "punctuality_score", nullable = false)
    private int punctualityScore = 3;

    @Column(name = "goals_summary", nullable = false, length = 500)
    private String goalsSummary = "";

    @Column(nullable = false, length = 500)
    private String strengths = "";

    @Column(nullable = false, length = 500)
    private String improvements = "";

    @Column(nullable = false, length = 24)
    private String status = "SUBMITTED";

    @Column(name = "reviewed_by", nullable = false, length = 23)
    private String reviewedBy;

    @Column(name = "reviewed_at", nullable = false)
    private LocalDate reviewedAt;

    public Long getId() { return id; }
    public Integer getEmployeeId() { return employeeId; }
    public void setEmployeeId(Integer employeeId) { this.employeeId = employeeId; }
    public Integer getReviewerEmployeeId() { return reviewerEmployeeId; }
    public void setReviewerEmployeeId(Integer reviewerEmployeeId) { this.reviewerEmployeeId = reviewerEmployeeId; }
    public String getReviewPeriod() { return reviewPeriod; }
    public void setReviewPeriod(String reviewPeriod) { this.reviewPeriod = reviewPeriod; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public int getQualityScore() { return qualityScore; }
    public void setQualityScore(int qualityScore) { this.qualityScore = qualityScore; }
    public int getProductivityScore() { return productivityScore; }
    public void setProductivityScore(int productivityScore) { this.productivityScore = productivityScore; }
    public int getTeamworkScore() { return teamworkScore; }
    public void setTeamworkScore(int teamworkScore) { this.teamworkScore = teamworkScore; }
    public int getCommunicationScore() { return communicationScore; }
    public void setCommunicationScore(int communicationScore) { this.communicationScore = communicationScore; }
    public int getPunctualityScore() { return punctualityScore; }
    public void setPunctualityScore(int punctualityScore) { this.punctualityScore = punctualityScore; }
    public String getGoalsSummary() { return goalsSummary; }
    public void setGoalsSummary(String goalsSummary) { this.goalsSummary = goalsSummary; }
    public String getStrengths() { return strengths; }
    public void setStrengths(String strengths) { this.strengths = strengths; }
    public String getImprovements() { return improvements; }
    public void setImprovements(String improvements) { this.improvements = improvements; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDate getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDate reviewedAt) { this.reviewedAt = reviewedAt; }
}
