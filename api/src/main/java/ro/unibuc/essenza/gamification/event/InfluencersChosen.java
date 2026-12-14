package ro.unibuc.essenza.gamification.event;

import java.time.YearMonth;

/** The monthly ranking ran (on schedule, at startup or from the admin page). */
public record InfluencersChosen(YearMonth month, int influencers) {
}
