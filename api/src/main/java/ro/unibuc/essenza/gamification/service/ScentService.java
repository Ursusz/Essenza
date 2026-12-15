package ro.unibuc.essenza.gamification.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.gamification.domain.BadgeMetric;
import ro.unibuc.essenza.gamification.domain.NoteFamily;
import ro.unibuc.essenza.gamification.domain.XpType;
import ro.unibuc.essenza.gamification.dto.AtlasView;
import ro.unibuc.essenza.gamification.dto.ScentProfileView;

/**
 * The notes atlas (every note met in a tried perfume is "discovered", 1 XP the first time) and the scent
 * profile (families weighted by what the member owns, tested, scanned and how they rated it), which also
 * gives the match between the member and any perfume.
 */
@Service
public class ScentService {

    static final int MIN_PERFUMES = 2;
    private static final String REF_NOTE = "NOTE";
    private static final int HIGHLIGHTED_NOTES = 4;

    private record Note(long id, String name, String layer) {
    }

    private final JdbcTemplate jdbc;
    private final GamificationService gamification;
    private final Map<String, NoteFamily> families = new java.util.concurrent.ConcurrentHashMap<>();

    public ScentService(JdbcTemplate jdbc, GamificationService gamification) {
        this.jdbc = jdbc;
        this.gamification = gamification;
    }

    /** Awards the notes of this perfume the member meets for the first time. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void discover(Rewards rewards, long userId, long perfumeId, Instant at) {
        List<String> fresh = new ArrayList<>();
        for (Note note : notes(List.of(perfumeId)).getOrDefault(perfumeId, List.of())) {
            if (gamification.award(rewards, userId, XpType.NOTE_DISCOVERY, REF_NOTE, note.id(), at)) {
                fresh.add(note.name());
            }
        }
        if (!fresh.isEmpty()) {
            String shown = String.join(", ", fresh.subList(0, Math.min(HIGHLIGHTED_NOTES, fresh.size())));
            String more = fresh.size() > HIGHLIGHTED_NOTES ? " și încă " + (fresh.size() - HIGHLIGHTED_NOTES) : "";
            gamification.highlight(rewards, (fresh.size() == 1 ? "Notă nouă în atlas: " : "Note noi în atlas: ")
                    + shown + more);
        }
        gamification.evaluateBadges(rewards, userId, BadgeMetric.NOTES_DISCOVERED);
    }

    @Transactional(readOnly = true)
    public AtlasView atlas(long userId) {
        Set<Long> discovered = new HashSet<>(jdbc.queryForList("""
                WITH me AS (SELECT CAST(? AS bigint) AS id)
                SELECT DISTINCT pn.note_id FROM perfume_note pn WHERE pn.perfume_id IN (""" + BadgeMetric.Tried.SQL + ")",
                Long.class, userId));
        Map<NoteFamily, List<String>> found = new EnumMap<>(NoteFamily.class);
        Map<NoteFamily, Integer> totals = new EnumMap<>(NoteFamily.class);
        jdbc.query("SELECT id, name FROM fragrance_note ORDER BY name", rs -> {
            NoteFamily family = family(rs.getString(2));
            totals.merge(family, 1, Integer::sum);
            if (discovered.contains(rs.getLong(1))) {
                found.computeIfAbsent(family, f -> new ArrayList<>()).add(rs.getString(2));
            }
        });
        List<AtlasView.Family> list = new ArrayList<>();
        for (NoteFamily family : NoteFamily.values()) {
            int total = totals.getOrDefault(family, 0);
            if (total > 0) {
                List<String> notes = found.getOrDefault(family, List.of());
                list.add(new AtlasView.Family(family.name(), family.label(), notes.size(), total, notes));
            }
        }
        return new AtlasView(discovered.size(), totals.values().stream().mapToInt(Integer::intValue).sum(), list);
    }

    @Transactional(readOnly = true)
    public ScentProfileView profile(long userId) {
        Taste taste = taste(userId);
        if (taste.perfumes() < MIN_PERFUMES) {
            return new ScentProfileView(false, taste.perfumes(), List.of(), List.of());
        }
        double sum = taste.families().values().stream().mapToDouble(Double::doubleValue).sum();
        List<ScentProfileView.Share> shares = taste.families().entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<NoteFamily, Double>comparingByValue().reversed())
                .map(e -> new ScentProfileView.Share(e.getKey().name(), e.getKey().label(),
                        Math.round(e.getValue() / sum * 1000) / 1000.0))
                .toList();
        List<String> top = taste.notes().entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(6).map(Map.Entry::getKey).toList();
        return new ScentProfileView(true, taste.perfumes(), shares, top);
    }

    /**
     * 0–100: the cosine between the member's families and the perfume's (65%) plus the share of the
     * perfume's notes the member already likes (35%). Null without a profile.
     */
    @Transactional(readOnly = true)
    public Integer match(long userId, long perfumeId) {
        Taste taste = taste(userId);
        if (taste.perfumes() < MIN_PERFUMES) {
            return null;
        }
        List<Note> notes = notes(List.of(perfumeId)).getOrDefault(perfumeId, List.of());
        if (notes.isEmpty()) {
            return null;
        }
        Map<NoteFamily, Double> perfume = vector(notes);
        double dot = 0;
        double a = 0;
        double b = 0;
        for (NoteFamily family : NoteFamily.values()) {
            double u = taste.families().getOrDefault(family, 0.0);
            double p = perfume.getOrDefault(family, 0.0);
            dot += u * p;
            a += u * u;
            b += p * p;
        }
        double cosine = a == 0 || b == 0 ? 0 : dot / Math.sqrt(a * b);
        long liked = notes.stream().filter(n -> taste.notes().getOrDefault(n.name(), 0.0) > 0).count();
        double overlap = (double) liked / notes.size();
        return (int) Math.round(Math.max(0, Math.min(1, 0.65 * cosine + 0.35 * overlap)) * 100);
    }

    private record Taste(int perfumes, Map<NoteFamily, Double> families, Map<String, Double> notes) {
    }

    // Owned 3, tested 1, wishlist 0.5, scanned 1, and a review adds (rating - 2.5): disliked perfumes pull away.
    private Taste taste(long userId) {
        Map<Long, Double> weights = new HashMap<>();
        jdbc.query("""
                WITH me AS (SELECT CAST(? AS bigint) AS id)
                SELECT perfume_id, sum(w) FROM (
                    SELECT DISTINCT s.matched_perfume_id AS perfume_id, 1.0 AS w
                      FROM scan s, me WHERE s.user_id = me.id AND s.status = 'CONFIRMED'
                    UNION ALL
                    SELECT r.perfume_id, r.rating - 2.5 FROM review r, me WHERE r.user_id = me.id
                    UNION ALL
                    SELECT w.perfume_id, CASE w.status WHEN 'OWNED' THEN 3 WHEN 'TESTED' THEN 1 ELSE 0.5 END
                      FROM wardrobe_item w, me WHERE w.user_id = me.id) t
                 GROUP BY perfume_id
                """, rs -> {
            weights.put(rs.getLong(1), rs.getDouble(2));
        }, userId);
        Map<Long, List<Note>> notes = notes(weights.keySet());
        Map<NoteFamily, Double> families = new EnumMap<>(NoteFamily.class);
        Map<String, Double> noteWeights = new HashMap<>();
        int liked = 0;
        for (Map.Entry<Long, Double> entry : weights.entrySet()) {
            List<Note> perfumeNotes = notes.getOrDefault(entry.getKey(), List.of());
            if (perfumeNotes.isEmpty()) {
                continue;
            }
            double weight = entry.getValue();
            if (weight > 0) {
                liked++;
            }
            vector(perfumeNotes).forEach((family, share) -> families.merge(family, weight * share, Double::sum));
            perfumeNotes.forEach(n -> noteWeights.merge(n.name(), weight, Double::sum));
        }
        families.replaceAll((family, value) -> Math.max(0, value));
        return new Taste(liked, families, noteWeights);
    }

    // Share of each family among a perfume's notes; notes without a family are left out.
    private Map<NoteFamily, Double> vector(List<Note> notes) {
        Map<NoteFamily, Double> vector = new EnumMap<>(NoteFamily.class);
        List<NoteFamily> known = notes.stream().map(n -> family(n.name())).filter(f -> f != NoteFamily.OTHER).toList();
        known.forEach(f -> vector.merge(f, 1.0 / known.size(), Double::sum));
        return vector;
    }

    private Map<Long, List<Note>> notes(Collection<Long> perfumeIds) {
        Map<Long, List<Note>> notes = new HashMap<>();
        if (perfumeIds.isEmpty()) {
            return notes;
        }
        jdbc.query("""
                SELECT pn.perfume_id, n.id, n.name, pn.layer FROM perfume_note pn JOIN fragrance_note n ON n.id = pn.note_id
                 WHERE pn.perfume_id = ANY (?) ORDER BY pn.perfume_id, n.id
                """, ps -> ps.setArray(1, ps.getConnection().createArrayOf("bigint", perfumeIds.toArray())), rs -> {
            notes.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                    .add(new Note(rs.getLong(2), rs.getString(3), rs.getString(4)));
        });
        return notes;
    }

    private NoteFamily family(String note) {
        return families.computeIfAbsent(note, NoteFamily::of);
    }

    /** Notes of a perfume by layer, for the daily guess. */
    List<String> notesOf(long perfumeId, String layer, int limit) {
        return notes(List.of(perfumeId)).getOrDefault(perfumeId, List.of()).stream()
                .filter(n -> n.layer().equals(layer)).map(Note::name).limit(limit).toList();
    }
}
