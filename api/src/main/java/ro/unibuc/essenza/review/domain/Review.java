package ro.unibuc.essenza.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import ro.unibuc.essenza.common.domain.ContentStatus;

@Entity
@Table(name = "review")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "perfume_id", nullable = false)
    private long perfumeId;

    @Column(nullable = false)
    private short rating;

    @Column(nullable = false)
    private short longevity;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private List<String> seasons = new ArrayList<>();

    @Column(columnDefinition = "text")
    private String body;

    @Column(name = "photo_key")
    private String photoKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ContentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Review() {
    }

    public Review(long userId, long perfumeId, int rating, int longevity, List<String> seasons, String body,
                  Instant createdAt) {
        this.userId = userId;
        this.perfumeId = perfumeId;
        this.rating = (short) rating;
        this.longevity = (short) longevity;
        this.seasons = new ArrayList<>(seasons);
        this.body = body;
        this.status = ContentStatus.VISIBLE;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public void attachPhoto(String key) {
        this.photoKey = key;
    }

    public void moderate(ContentStatus status, Instant at) {
        this.status = status;
        this.updatedAt = at;
    }

    public Long getId() {
        return id;
    }

    public long getUserId() {
        return userId;
    }

    public long getPerfumeId() {
        return perfumeId;
    }

    public int getRating() {
        return rating;
    }

    public int getLongevity() {
        return longevity;
    }

    public List<String> getSeasons() {
        return List.copyOf(seasons);
    }

    public String getBody() {
        return body;
    }

    public String getPhotoKey() {
        return photoKey;
    }

    public ContentStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
