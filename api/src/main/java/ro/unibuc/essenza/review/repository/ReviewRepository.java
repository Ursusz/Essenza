package ro.unibuc.essenza.review.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.unibuc.essenza.common.domain.ContentStatus;
import ro.unibuc.essenza.review.domain.Review;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByPerfumeIdAndStatusOrderByCreatedAtDesc(long perfumeId, ContentStatus status);

    boolean existsByUserIdAndPerfumeId(long userId, long perfumeId);

    List<Review> findTop50ByStatusOrderByCreatedAtDesc(ContentStatus status);
}
