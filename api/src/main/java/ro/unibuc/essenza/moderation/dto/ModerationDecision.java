package ro.unibuc.essenza.moderation.dto;

import jakarta.validation.constraints.Size;

/** Optional message of the admin to the members who reported the content. */
public record ModerationDecision(@Size(max = 300, message = "Mesajul are cel mult 300 de caractere.") String comment) {

    public String trimmedComment() {
        return comment == null || comment.isBlank() ? null : comment.trim();
    }
}
