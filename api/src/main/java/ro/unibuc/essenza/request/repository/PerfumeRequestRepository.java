package ro.unibuc.essenza.request.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.unibuc.essenza.request.domain.PerfumeRequest;
import ro.unibuc.essenza.request.domain.PerfumeRequestStatus;

public interface PerfumeRequestRepository extends JpaRepository<PerfumeRequest, Long> {

    List<PerfumeRequest> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<PerfumeRequest> findByStatusOrderByCreatedAtAsc(PerfumeRequestStatus status);

    long countByUserIdAndStatus(Long userId, PerfumeRequestStatus status);

    // Two admins answering the same request at once: the second one waits and then sees it reviewed.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PerfumeRequest r where r.id = :id")
    Optional<PerfumeRequest> findForReview(@Param("id") Long id);
}
