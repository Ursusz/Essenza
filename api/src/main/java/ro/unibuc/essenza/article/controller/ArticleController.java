package ro.unibuc.essenza.article.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.article.domain.ArticleKind;
import ro.unibuc.essenza.article.dto.ArticleCard;
import ro.unibuc.essenza.article.dto.ArticleRequest;
import ro.unibuc.essenza.article.dto.ArticleView;
import ro.unibuc.essenza.article.service.ArticleService;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.catalog.domain.Season;

@RestController
@RequestMapping("/articles")
public class ArticleController {

    private final ArticleService articles;
    private final CurrentUser currentUser;

    public ArticleController(ArticleService articles, CurrentUser currentUser) {
        this.articles = articles;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<ArticleCard> list(@RequestParam(required = false) ArticleKind kind,
                                  @RequestParam(required = false) Season season) {
        return articles.list(kind, season);
    }

    @GetMapping("/{id}")
    public ArticleView get(@PathVariable long id) {
        return articles.get(id, currentUser.id().orElse(null));
    }

    @PostMapping
    public ResponseEntity<ArticleView> publish(@Valid @RequestBody ArticleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(articles.publish(currentUser.requireId(), request));
    }

    @PutMapping("/{id}")
    public ArticleView update(@PathVariable long id, @Valid @RequestBody ArticleRequest request) {
        return articles.update(currentUser.requireId(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        articles.delete(currentUser.requireId(), id);
        return ResponseEntity.noContent().build();
    }
}
