package ro.unibuc.essenza.request.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "perfume_request")
public class PerfumeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "scan_id")
    private UUID scanId;

    @Column(name = "brand_name", nullable = false, length = 100)
    private String brandName;

    @Column(name = "perfume_name", nullable = false, length = 200)
    private String perfumeName;

    @Column(length = 30)
    private String concentration;

    @Column(columnDefinition = "text")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PerfumeRequestStatus status;

    @Column(name = "admin_comment", columnDefinition = "text")
    private String adminComment;

    @Column(name = "perfume_id")
    private Long perfumeId;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected PerfumeRequest() {
    }

    public PerfumeRequest(long userId, UUID scanId, String brandName, String perfumeName, String concentration,
                          String note, Instant createdAt) {
        this.userId = userId;
        this.scanId = scanId;
        this.brandName = brandName;
        this.perfumeName = perfumeName;
        this.concentration = concentration;
        this.note = note;
        this.status = PerfumeRequestStatus.PENDING;
        this.createdAt = createdAt;
    }

    public void approve(long perfumeId, long adminId, String brandName, String perfumeName, String concentration,
                        String comment, Instant now) {
        this.status = PerfumeRequestStatus.APPROVED;
        this.perfumeId = perfumeId;
        this.brandName = brandName;
        this.perfumeName = perfumeName;
        this.concentration = concentration;
        review(adminId, comment, now);
    }

    public void reject(long adminId, String comment, Instant now) {
        this.status = PerfumeRequestStatus.REJECTED;
        review(adminId, comment, now);
    }

    private void review(long adminId, String comment, Instant now) {
        this.reviewedBy = adminId;
        this.adminComment = comment;
        this.reviewedAt = now;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public UUID getScanId() {
        return scanId;
    }

    public String getBrandName() {
        return brandName;
    }

    public String getPerfumeName() {
        return perfumeName;
    }

    public String getConcentration() {
        return concentration;
    }

    public String getNote() {
        return note;
    }

    public PerfumeRequestStatus getStatus() {
        return status;
    }

    public String getAdminComment() {
        return adminComment;
    }

    public Long getPerfumeId() {
        return perfumeId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }
}
