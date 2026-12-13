package ro.unibuc.essenza.gamification.domain;

/** XP events of the design report (Table 3.3); a daily limit of 0 means no limit. */
public enum XpType {
    REVIEW_BASE(10, 10),
    REVIEW_TEXT(15, 0),
    REVIEW_PHOTO(10, 0),
    WARDROBE_ADD(5, 10),
    AUTH_CHECK_DONE(10, 3),
    COUNTERFEIT_REPORT(10, 2),
    SCAN_CONFIRM(5, 5),
    REVIEW_AFTER_SCAN(5, 0),
    AUTH_AFTER_SCAN(5, 0),
    QUEST_REWARD(0, 0);

    private final int points;
    private final int dailyLimit;

    XpType(int points, int dailyLimit) {
        this.points = points;
        this.dailyLimit = dailyLimit;
    }

    public int points() {
        return points;
    }

    public int dailyLimit() {
        return dailyLimit;
    }
}
