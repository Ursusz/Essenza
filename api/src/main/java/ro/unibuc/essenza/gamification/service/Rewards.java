package ro.unibuc.essenza.gamification.service;

import java.util.ArrayList;
import java.util.List;

/** What one action earned: XP (quest rewards included), new badges, completed quests and highlights. */
public final class Rewards {

    private int xp;
    private final List<String> newBadges = new ArrayList<>();
    private final List<String> completedQuests = new ArrayList<>();
    private final List<String> highlights = new ArrayList<>();
    private Integer streak;

    void addXp(int points) {
        xp += points;
    }

    void addBadge(String name) {
        newBadges.add(name);
    }

    void addQuest(String title) {
        completedQuests.add(title);
    }

    void addHighlight(String text) {
        highlights.add(text);
    }

    void streak(int days) {
        streak = days;
    }

    public int xp() {
        return xp;
    }

    public List<String> newBadges() {
        return List.copyOf(newBadges);
    }

    public List<String> completedQuests() {
        return List.copyOf(completedQuests);
    }

    /** Notes discovered, hunt targets found, streak milestones: one line each, shown after the action. */
    public List<String> highlights() {
        return List.copyOf(highlights);
    }

    /** The streak, when this action was the member's first of the day; otherwise null. */
    public Integer streak() {
        return streak;
    }
}
