package ro.unibuc.essenza.scan.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.unibuc.essenza.scan.domain.ScanCandidate;

public interface ScanCandidateRepository extends JpaRepository<ScanCandidate, ScanCandidate.Key> {

    List<ScanCandidate> findByScanIdOrderByRank(UUID scanId);

    boolean existsByScanIdAndPerfumeId(UUID scanId, Long perfumeId);
}
