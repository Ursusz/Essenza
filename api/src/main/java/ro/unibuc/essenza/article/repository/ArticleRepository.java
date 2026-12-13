package ro.unibuc.essenza.article.repository;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ro.unibuc.essenza.article.domain.Article;
import ro.unibuc.essenza.common.domain.ContentStatus;

public interface ArticleRepository extends JpaRepository<Article, Long> {

    List<Article> findTop50ByStatusOrderByCreatedAtDesc(ContentStatus status);

    long countByAuthorIdAndCreatedAtGreaterThanEqual(long authorId, Instant since);
}
