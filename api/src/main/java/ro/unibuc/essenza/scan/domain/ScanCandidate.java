package ro.unibuc.essenza.scan.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "scan_candidate")
@IdClass(ScanCandidate.Key.class)
public class ScanCandidate {

    @Id
    @Column(name = "scan_id")
    private UUID scanId;

    @Id
    @Column(name = "rank")
    private Short rank;

    @Column(name = "perfume_id", nullable = false)
    private Long perfumeId;

    @Column(nullable = false)
    private double similarity;

    protected ScanCandidate() {
    }

    public ScanCandidate(UUID scanId, int rank, long perfumeId, double similarity) {
        this.scanId = scanId;
        this.rank = (short) rank;
        this.perfumeId = perfumeId;
        this.similarity = similarity;
    }

    public UUID getScanId() {
        return scanId;
    }

    public int getRank() {
        return rank;
    }

    public Long getPerfumeId() {
        return perfumeId;
    }

    public double getSimilarity() {
        return similarity;
    }

    public static class Key implements Serializable {

        private UUID scanId;
        private Short rank;

        protected Key() {
        }

        public Key(UUID scanId, Short rank) {
            this.scanId = scanId;
            this.rank = rank;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key other && Objects.equals(scanId, other.scanId) && Objects.equals(rank, other.rank);
        }

        @Override
        public int hashCode() {
            return Objects.hash(scanId, rank);
        }
    }
}
