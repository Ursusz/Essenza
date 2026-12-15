package ro.unibuc.essenza.scan.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanStatus;

// All state changes are conditional updates on the expected current status: a duplicated or
// concurrent request updates 0 rows instead of applying the transition twice.
public interface ScanRepository extends JpaRepository<Scan, UUID> {

    /** DRAFT -> PROCESSING: the photo moves to {@code imageKey}, under uploads/. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Scan s
               set s.status = ro.unibuc.essenza.scan.domain.ScanStatus.PROCESSING,
                   s.imageKey = :imageKey,
                   s.submittedAt = :submittedAt
             where s.id = :id
               and s.status = ro.unibuc.essenza.scan.domain.ScanStatus.DRAFT
            """)
    int submit(@Param("id") UUID id, @Param("imageKey") String imageKey, @Param("submittedAt") Instant submittedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from Scan s
             where s.id = :id
               and s.status = ro.unibuc.essenza.scan.domain.ScanStatus.DRAFT
            """)
    int deleteDraft(@Param("id") UUID id);

    List<Scan> findTop100ByStatusAndCreatedAtBefore(ScanStatus status, Instant cutoff);

    boolean existsByIdAndStatusNot(UUID id, ScanStatus status);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Scan s
               set s.status = :status,
                   s.qualityScore = :qualityScore,
                   s.qualityIssues = :qualityIssues,
                   s.topScore = :topScore,
                   s.matchedPerfumeId = :matchedPerfumeId
             where s.id = :id
               and s.status = ro.unibuc.essenza.scan.domain.ScanStatus.PROCESSING
            """)
    int completeAnalysis(@Param("id") UUID id,
                         @Param("status") ScanStatus status,
                         @Param("qualityScore") Double qualityScore,
                         @Param("qualityIssues") List<String> qualityIssues,
                         @Param("topScore") Double topScore,
                         @Param("matchedPerfumeId") Long matchedPerfumeId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Scan s
               set s.status = ro.unibuc.essenza.scan.domain.ScanStatus.CONFIRMED,
                   s.matchedPerfumeId = :perfumeId,
                   s.confirmedAt = :confirmedAt
             where s.id = :id
               and s.status in (ro.unibuc.essenza.scan.domain.ScanStatus.MATCHED,
                                ro.unibuc.essenza.scan.domain.ScanStatus.AMBIGUOUS)
            """)
    int confirm(@Param("id") UUID id,
                @Param("perfumeId") Long perfumeId,
                @Param("confirmedAt") Instant confirmedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Scan s
               set s.status = :to,
                   s.matchedPerfumeId = null
             where s.id = :id
               and s.status = :from
            """)
    int reject(@Param("id") UUID id, @Param("from") ScanStatus from, @Param("to") ScanStatus to);

    boolean existsByUserIdAndMatchedPerfumeIdAndStatusAndConfirmedAtGreaterThanEqual(
            Long userId, Long matchedPerfumeId, ScanStatus status, Instant since);

    /** PROCESSING -> ERROR, for a failed upload or a scan past the processing timeout. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Scan s
               set s.status = ro.unibuc.essenza.scan.domain.ScanStatus.ERROR
             where s.id = :id
               and s.status = ro.unibuc.essenza.scan.domain.ScanStatus.PROCESSING
            """)
    int markError(@Param("id") UUID id);
}
