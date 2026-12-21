package com.eims.api.service;

import com.eims.api.dto.Dtos.DocumentDto;
import com.eims.api.dto.Dtos.ReviewDto;
import com.eims.api.entity.Employee;
import com.eims.api.entity.EmployeeDocument;
import com.eims.api.entity.HrProfile;
import com.eims.api.entity.PerformanceReview;
import com.eims.api.repository.EmployeeDocumentRepository;
import com.eims.api.repository.EmployeeRepository;
import com.eims.api.repository.HrProfileRepository;
import com.eims.api.repository.PerformanceReviewRepository;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PerformanceAndDocService {
    private static final Set<String> DOC_TYPES = Set.of(
            "CONTRACT", "ID_CARD", "EDUCATIONAL_CERT", "TRAINING_CERT",
            "EXPERIENCE_LETTER", "CERTIFICATE", "TAX_FORM", "OTHER");

    private final PerformanceReviewRepository reviewRepo;
    private final EmployeeDocumentRepository docRepo;
    private final EmployeeRepository empRepo;
    private final HrProfileRepository profileRepo;
    private final GovernanceService governance;

    public PerformanceAndDocService(
            PerformanceReviewRepository reviewRepo,
            EmployeeDocumentRepository docRepo,
            EmployeeRepository empRepo,
            HrProfileRepository profileRepo,
            GovernanceService governance) {
        this.reviewRepo = reviewRepo;
        this.docRepo = docRepo;
        this.empRepo = empRepo;
        this.profileRepo = profileRepo;
        this.governance = governance;
    }

    public List<Map<String, Object>> listReviews(String role, Integer actorEmpId) {
        List<PerformanceReview> list;
        if ("ADMIN".equals(role) || "HR".equals(role)) {
            list = reviewRepo.findAllByOrderByReviewedAtDescIdDesc();
        } else if ("MANAGER".equals(role)) {
            List<Integer> teamIds = profileRepo.findByManagerId(actorEmpId).stream()
                    .map(HrProfile::getEmployeeId).collect(Collectors.toList());
            teamIds.add(actorEmpId);
            list = reviewRepo.findByEmployeeIdInOrderByReviewedAtDescIdDesc(teamIds);
        } else {
            list = reviewRepo.findByEmployeeIdOrderByReviewedAtDescIdDesc(actorEmpId);
        }
        Map<Integer, String> names = employeeNames();
        return list.stream().map(pr -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", pr.getId());
            m.put("employeeId", pr.getEmployeeId());
            m.put("employeeName", names.getOrDefault(pr.getEmployeeId(), "#" + pr.getEmployeeId()));
            m.put("reviewPeriod", pr.getReviewPeriod());
            m.put("rating", pr.getRating());
            m.put("qualityScore", pr.getQualityScore());
            m.put("productivityScore", pr.getProductivityScore());
            m.put("teamworkScore", pr.getTeamworkScore());
            m.put("communicationScore", pr.getCommunicationScore());
            m.put("punctualityScore", pr.getPunctualityScore());
            m.put("goalsSummary", pr.getGoalsSummary());
            m.put("strengths", pr.getStrengths());
            m.put("improvements", pr.getImprovements());
            m.put("status", pr.getStatus());
            m.put("reviewedBy", pr.getReviewedBy());
            m.put("reviewedAt", pr.getReviewedAt());
            return m;
        }).toList();
    }

    @Transactional
    public PerformanceReview addReview(String actor, String role, Integer actorEmpId, ReviewDto dto) {
        if ("MANAGER".equals(role) && actorEmpId != null && actorEmpId.equals(dto.employeeId())) {
            throw new IllegalArgumentException("Managers cannot submit performance reviews for themselves.");
        }
        int avg = (int) Math.round(
                (dto.qualityScore() + dto.productivityScore() + dto.teamworkScore()
                        + dto.communicationScore() + dto.punctualityScore()) / 5.0);
        PerformanceReview pr = new PerformanceReview();
        pr.setEmployeeId(dto.employeeId());
        pr.setReviewerEmployeeId(actorEmpId);
        pr.setReviewPeriod(dto.reviewPeriod().trim());
        pr.setRating(avg);
        pr.setQualityScore(dto.qualityScore());
        pr.setProductivityScore(dto.productivityScore());
        pr.setTeamworkScore(dto.teamworkScore());
        pr.setCommunicationScore(dto.communicationScore());
        pr.setPunctualityScore(dto.punctualityScore());
        pr.setGoalsSummary(dto.goalsSummary() == null ? "" : dto.goalsSummary().trim());
        pr.setStrengths(dto.strengths() == null ? "" : dto.strengths().trim());
        pr.setImprovements(dto.improvements() == null ? "" : dto.improvements().trim());
        pr.setStatus("SUBMITTED");
        pr.setReviewedBy(actor);
        pr.setReviewedAt(dto.reviewedAt());
        PerformanceReview saved = reviewRepo.save(pr);

        governance.notifyEmployee(dto.employeeId(), "ACTION", "New performance review",
                "Performance review for " + dto.reviewPeriod() + " is ready for acknowledgement.", "reviews");
        governance.audit(actor, "PERFORMANCE_REVIEW_ADDED", "PERFORMANCE",
                "employee:" + dto.employeeId(), "SUCCESS", dto.reviewPeriod() + " rating=" + avg + "/5");
        return saved;
    }

    @Transactional
    public void acknowledgeReview(String actor, Integer employeeId, Long reviewId) {
        PerformanceReview pr = reviewRepo.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Performance review not found."));
        if (!pr.getEmployeeId().equals(employeeId) || !"SUBMITTED".equals(pr.getStatus())) {
            throw new IllegalArgumentException("Review is not available for acknowledgement.");
        }
        pr.setStatus("ACKNOWLEDGED");
        reviewRepo.save(pr);
        governance.audit(actor, "PERFORMANCE_REVIEW_ACK", "PERFORMANCE", "review:" + reviewId,
                "SUCCESS", "Receipt acknowledged");
    }

    public List<Map<String, Object>> listDocuments(String role, Integer actorEmpId) {
        List<EmployeeDocument> list = ("ADMIN".equals(role) || "HR".equals(role))
                ? docRepo.findAllByOrderByIdDesc()
                : docRepo.findByEmployeeIdOrderByIdDesc(actorEmpId);
        Map<Integer, String> names = employeeNames();
        LocalDate today = LocalDate.now();
        LocalDate cutoff = today.plusDays(30);
        return list.stream().map(d -> {
            String status = "VALID";
            if (d.getExpiryDate() != null) {
                if (d.getExpiryDate().isBefore(today)) status = "EXPIRED";
                else if (!d.getExpiryDate().isAfter(cutoff)) status = "EXPIRING_SOON";
            }
            Map<String, Object> m = new HashMap<>();
            m.put("id", d.getId());
            m.put("employeeId", d.getEmployeeId());
            m.put("employeeName", names.getOrDefault(d.getEmployeeId(), "#" + d.getEmployeeId()));
            m.put("docType", d.getDocType());
            m.put("title", d.getTitle());
            m.put("filePath", d.getFilePath());
            m.put("issueDate", d.getIssueDate());
            m.put("expiryDate", d.getExpiryDate());
            m.put("docStatus", status);
            m.put("notes", d.getNotes());
            m.put("uploadedBy", d.getUploadedBy());
            m.put("uploadedAt", d.getUploadedAt());
            return m;
        }).toList();
    }

    @Transactional
    public EmployeeDocument addDocument(String actor, DocumentDto dto) {
        String type = dto.docType().trim().toUpperCase(Locale.ROOT);
        if (!DOC_TYPES.contains(type)) {
            throw new IllegalArgumentException("Invalid document type.");
        }
        if (dto.issueDate() != null && dto.expiryDate() != null && dto.expiryDate().isBefore(dto.issueDate())) {
            throw new IllegalArgumentException("Document expiry date cannot be before issue date.");
        }
        EmployeeDocument doc = new EmployeeDocument();
        doc.setEmployeeId(dto.employeeId());
        doc.setDocType(type);
        doc.setTitle(dto.title().trim());
        doc.setFilePath(dto.filePath() == null ? "" : dto.filePath().trim());
        doc.setIssueDate(dto.issueDate());
        doc.setExpiryDate(dto.expiryDate());
        doc.setNotes(dto.notes() == null ? "" : dto.notes().trim());
        doc.setUploadedBy(actor);
        EmployeeDocument saved = docRepo.save(doc);
        governance.audit(actor, "DOCUMENT_ADDED", "DOCUMENTS", "employee:" + dto.employeeId(),
                "SUCCESS", type + ": " + doc.getTitle());
        return saved;
    }

    @Transactional
    public void deleteDocument(String actor, Long id) {
        if (!docRepo.existsById(id)) {
            throw new IllegalArgumentException("Document not found.");
        }
        docRepo.deleteById(id);
        governance.audit(actor, "DOCUMENT_DELETED", "DOCUMENTS", "document:" + id, "SUCCESS", "");
    }

    private Map<Integer, String> employeeNames() {
        return empRepo.findAll().stream().collect(Collectors.toMap(Employee::getId, Employee::fullName));
    }
}
