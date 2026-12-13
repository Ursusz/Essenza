package ro.unibuc.essenza.gamification.service;

import java.util.ArrayList;
import java.util.List;

/** What one action earned: XP (quest rewards included), new badges and completed quests. */
public final class Rewards {

    private int xp;
    private final List<String> newBadges = new ArrayList<>();
    private final List<String> completedQuests = new ArrayList<>();

    void addXp(int points) {
        xp += points;
    }

    void addBadge(String name) {
        newBadges.add(name);
    }

    void addQuest(String title) {
        completedQuests.add(title);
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
}
