package ro.unibuc.essenza.scan.dto;

import java.util.List;
import java.util.UUID;
import ro.unibuc.essenza.gamification.dto.LevelProgress;
import ro.unibuc.essenza.gamification.dto.RewardSummary;
import ro.unibuc.essenza.scan.domain.ScanStatus;

/** Design report 8.6: the confirmed scan with what it earned, so S05 can show it right away. */
public record ScanConfirmationResponse(UUID scanId, ScanStatus status, long perfumeId, int xpAwarded, Integer level,
                                       List<String> newBadges, List<String> completedQuests,
                                       List<String> unlockedAvatars, LevelProgress progress, List<String> highlights,
                                       Integer streak) {

    public static ScanConfirmationResponse of(UUID scanId, long perfumeId, RewardSummary rewards) {
        return new ScanConfirmationResponse(scanId, ScanStatus.CONFIRMED, perfumeId, rewards.xpAwarded(),
                rewards.level(), rewards.newBadges(), rewards.completedQuests(), rewards.unlockedAvatars(),
                rewards.progress(), rewards.highlights(), rewards.streak());
    }
}
