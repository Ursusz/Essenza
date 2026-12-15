package ro.unibuc.essenza.gamification.dto;

import java.time.LocalDate;
import java.util.List;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;

/**
 * The daily guess: the same puzzle for everyone, one answer a day. The answer is only sent back once
 * the member played ({@code attempt}).
 */
public record GuessView(LocalDate day, int number, Clues clues, List<PerfumeSummary> options, Attempt attempt,
                        Stats stats) {

    public record Clues(List<String> top, List<String> middle, List<String> base, Integer releaseYear,
                        String concentration) {
    }

    public record Attempt(long chosenId, boolean correct, long answerId) {
    }

    public record Stats(int played, int wins) {
    }
}
