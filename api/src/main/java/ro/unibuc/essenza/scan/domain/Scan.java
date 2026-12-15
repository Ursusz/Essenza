package ro.unibuc.essenza.scan.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// The user is kept as a plain id: the scan module doesn't touch the auth module's tables.
@Entity
@Table(name = "scan")
public class Scan {

    @Id
    private UUID id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "image_key", nullable = false)
    private String imageKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ScanStatus status;

    @Column(name = "quality_score")
    private Double qualityScore;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "quality_issues", nullable = false, columnDefinition = "text[]")
    private List<String> qualityIssues = new ArrayList<>();

    @Column(name = "top_score")
    private Double topScore;

    @Column(name = "matched_perfume_id")
    private Long matchedPerfumeId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    protected Scan() {
    }

    /** A new scan, a DRAFT until the user has seen the photo and sends it to the analysis. */
    public Scan(UUID id, Long userId, String imageKey, Instant createdAt) {
        this.id = id;
        this.userId = userId;
        this.imageKey = imageKey;
        this.status = ScanStatus.DRAFT;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getImageKey() {
        return imageKey;
    }

    public ScanStatus getStatus() {
        return status;
    }

    public Double getQualityScore() {
        return qualityScore;
    }

    public List<String> getQualityIssues() {
        return List.copyOf(qualityIssues);
    }

    public Double getTopScore() {
        return topScore;
    }

    public Long getMatchedPerfumeId() {
        return matchedPerfumeId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    /** Null while DRAFT. */
    public Instant getSubmittedAt() {
        return submittedAt;
    }
}
