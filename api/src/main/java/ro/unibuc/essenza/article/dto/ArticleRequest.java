package ro.unibuc.essenza.article.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import ro.unibuc.essenza.article.domain.ArticleKind;
import ro.unibuc.essenza.catalog.domain.Season;

/** S16 Scrie articol; the rules that depend on the kind are checked by ArticleService. */
public record ArticleRequest(
        @NotNull(message = "Alege tipul articolului.") ArticleKind kind,
        Season season,
        @NotBlank(message = "Titlul este obligatoriu.") @Size(max = 200, message = "Titlul are cel mult 200 de caractere.")
        String title,
        @NotBlank(message = "Textul este obligatoriu.") @Size(max = 5000, message = "Textul are cel mult 5000 de caractere.")
        String body,
        @NotNull(message = "Alege parfumurile articolului.") List<@NotNull Long> perfumeIds) {
}
