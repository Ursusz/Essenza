package ro.unibuc.essenza.gamification.dto;

import java.time.LocalDate;
import java.util.List;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;

/** The weekly hunt: 5 popular perfumes to find in a shop and scan before Sunday night. */
public record HuntView(LocalDate weekStart, LocalDate weekEnd, int found, int targetXp, int completeXp,
                       List<Target> targets) {

    public record Target(PerfumeSummary perfume, boolean found) {
    }
}
