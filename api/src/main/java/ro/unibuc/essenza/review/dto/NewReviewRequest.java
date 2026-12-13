package ro.unibuc.essenza.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import ro.unibuc.essenza.catalog.domain.Season;

/** S07 Scrie recenzie (F-M04, design report 8.3). */
public record NewReviewRequest(
        @NotNull(message = "Alege o notă.") @Min(value = 1, message = "Nota este între 1 și 5.")
        @Max(value = 5, message = "Nota este între 1 și 5.") Integer rating,
        @NotNull(message = "Alege longevitatea.") @Min(value = 1, message = "Longevitatea este între 1 și 5.")
        @Max(value = 5, message = "Longevitatea este între 1 și 5.") Integer longevity,
        List<@NotNull Season> seasons,
        @Size(max = 2000, message = "Textul are cel mult 2000 de caractere.") String body) {

    public static final int BONUS_TEXT_LENGTH = 80;

    public List<Season> seasonsOrEmpty() {
        return seasons == null ? List.of() : seasons.stream().distinct().toList();
    }

    public String trimmedBody() {
        return body == null || body.isBlank() ? null : body.trim();
    }
}
