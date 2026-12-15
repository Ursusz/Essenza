package ro.unibuc.essenza.gamification.dto;

import java.util.List;

/**
 * The member's taste, from what they own, tested, scanned and rated: the share of each family and the
 * notes they meet most often. {@code ready} is false until it rests on at least 2 perfumes.
 */
public record ScentProfileView(boolean ready, int basedOn, List<Share> families, List<String> topNotes) {

    public record Share(String family, String label, double share) {
    }
}
