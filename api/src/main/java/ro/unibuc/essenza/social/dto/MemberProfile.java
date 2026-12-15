package ro.unibuc.essenza.social.dto;

import java.util.List;

/** Public profile of a member: no e-mail, and only what they did in the app. */
public record MemberProfile(MemberCard member, int xpTotal, int reviews, int scans, int wardrobe, int badges,
                            int followers, int following, boolean me, List<Activity> recent) {
}
