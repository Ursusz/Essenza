package ro.unibuc.essenza.social.dto;

/** Another member as shown in search, follow lists and the feed. */
public record MemberCard(long id, String displayName, String avatar, int level, boolean influencer,
                         boolean following) {
}
