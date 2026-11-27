package ro.unibuc.essenza.scan.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.unibuc.essenza.scan.domain.Scan;
import ro.unibuc.essenza.scan.domain.ScanStatus;

public interface ScanRepository extends JpaRepository<Scan, UUID> {

    /**
     * Conditional on status PROCESSING, so a duplicated or concurrent callback updates 0 rows
     * and is ignored. Returns the number of updated rows.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Scan s
               set s.status = :status,
                   s.qualityScore = :qualityScore,
                   s.qualityIssues = :qualityIssues,
                   s.topScore = :topScore
             where s.id = :id
               and s.status = ro.unibuc.essenza.scan.domain.ScanStatus.PROCESSING
            """)
    int completeAnalysis(@Param("id") UUID id,
                         @Param("status") ScanStatus status,
                         @Param("qualityScore") Double qualityScore,
                         @Param("qualityIssues") List<String> qualityIssues,
                         @Param("topScore") Double topScore);
}
