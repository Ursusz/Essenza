package ro.unibuc.essenza.article.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import ro.unibuc.essenza.catalog.domain.Season;
import ro.unibuc.essenza.common.domain.ContentStatus;

@Entity
@Table(name = "article")
public class Article {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "author_id", nullable = false)
    private long authorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ArticleKind kind;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Season season;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ContentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Article() {
    }

    public Article(long authorId, Instant createdAt) {
        this.authorId = authorId;
        this.status = ContentStatus.VISIBLE;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public void write(ArticleKind kind, Season season, String title, String body, Instant at) {
        this.kind = kind;
        this.season = season;
        this.title = title;
        this.body = body;
        this.updatedAt = at;
    }

    public void moderate(ContentStatus status, Instant at) {
        this.status = status;
        this.updatedAt = at;
    }

    public Long getId() {
        return id;
    }

    public long getAuthorId() {
        return authorId;
    }

    public ArticleKind getKind() {
        return kind;
    }

    public Season getSeason() {
        return season;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public ContentStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
