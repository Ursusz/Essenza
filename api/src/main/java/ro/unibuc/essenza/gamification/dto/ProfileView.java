package ro.unibuc.essenza.gamification.dto;

import java.util.List;
import ro.unibuc.essenza.auth.dto.UserView;

/** S11 Profil: level and progress to the next one, statistics and badges. */
public record ProfileView(UserView user, int level, int levelXp, int nextLevelXp, Stats stats,
                          List<BadgeView> badges) {

    public record Stats(int reviews, int scansConfirmed, int wardrobe, int badges) {
    }
}
