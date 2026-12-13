package ro.unibuc.essenza.wardrobe.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "wardrobe_item")
@IdClass(WardrobeItem.Key.class)
public class WardrobeItem {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Id
    @Column(name = "perfume_id")
    private Long perfumeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private WardrobeStatus status;

    @Column(name = "added_at", nullable = false, updatable = false)
    private Instant addedAt;

    protected WardrobeItem() {
    }

    public WardrobeItem(long userId, long perfumeId, WardrobeStatus status, Instant addedAt) {
        this.userId = userId;
        this.perfumeId = perfumeId;
        this.status = status;
        this.addedAt = addedAt;
    }

    public void moveTo(WardrobeStatus status) {
        this.status = status;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getPerfumeId() {
        return perfumeId;
    }

    public WardrobeStatus getStatus() {
        return status;
    }

    public Instant getAddedAt() {
        return addedAt;
    }

    public static class Key implements Serializable {

        private Long userId;
        private Long perfumeId;

        protected Key() {
        }

        public Key(Long userId, Long perfumeId) {
            this.userId = userId;
            this.perfumeId = perfumeId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key other && Objects.equals(userId, other.userId)
                    && Objects.equals(perfumeId, other.perfumeId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, perfumeId);
        }
    }
}
