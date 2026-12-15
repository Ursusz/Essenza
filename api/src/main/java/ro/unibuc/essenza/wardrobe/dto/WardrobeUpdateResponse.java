package ro.unibuc.essenza.wardrobe.dto;

import java.util.List;

public record WardrobeUpdateResponse(WardrobeItemView item, int xpAwarded, List<String> newBadges,
                                     List<String> highlights, Integer streak) {
}
