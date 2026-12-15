package ro.unibuc.essenza.gamification.domain;

import java.util.List;
import java.util.Locale;

/**
 * Olfactory families of the notes atlas and of the scent profile. The catalog's notes have no family
 * (Fragrantica lists them by name), so they are classified by keywords; the order of the checks
 * matters ("orange blossom" is floral, "ambroxan" is musky, not amber).
 */
public enum NoteFamily {
    MUSKY("Mosc și piele", List.of("musk", "musks", "leather", "ambergris", "ambrette", "ambroxan", "ambrox",
            "civet", "castoreum", "suede", "animalic", "cashmeran",
            "animal", "civetta", "hyrax", "skin", "costus", "cetalox", "ambrettolide", "ambrarome")),
    FLORAL("Florale", List.of("rose", "jasmine", "jasmin", "iris", "orris", "violet", "tuberose", "lily", "peony",
            "ylang", "magnolia", "freesia", "geranium", "gardenia", "orchid", "lilac", "mimosa", "heliotrope",
            "neroli", "blossom", "flower", "floral", "carnation", "hyacinth", "narcissus", "honeysuckle", "lotus",
            "osmanthus", "frangipani", "cyclamen", "champaca", "plumeria", "daisy", "camellia", "wisteria",
            "chamomile", "lavandin", "petals", "petal",
            "immortelle", "hibiscus", "marigold", "tagetes", "hedione", "hawthorn", "hiacynth", "broom", "syringa", "datura", "tulip", "locust", "palmarosa", "amaryllis", "acacia", "acácia", "pitosporum", "cereus", "poppy", "pelargonium", "dahlia", "camelia", "mignonette", "stephanotis", "liatris", "holly", "gentiana", "mahonial", "hortensia", "nasturtium", "clover", "solar")),
    GOURMAND("Gurmande", List.of("vanilla", "caramel", "chocolate", "cocoa", "cacao", "coffee", "honey", "praline",
            "almond", "sugar", "tonka", "milk", "cream", "cake", "candy", "marshmallow", "licorice", "hazelnut",
            "pistachio", "toffee", "rum", "cognac", "whiskey", "whisky", "bread", "rice", "sweet", "butter",
            "biscuit", "cookie", "meringue", "nougat", "chestnut", "gourmand",
            "vanille", "vanila", "coumarin", "beeswax", "champagne", "sorbet", "gin", "liquor", "sesame", "walnut", "wine", "vodka", "truffle", "maple", "macarons", "macaron", "wheat", "brandy", "amaretto", "popcorn", "cola", "custard", "malt", "maltol", "creme", "brulee", "marshamallow", "colada", "bran", "caviar", "dates")),
    CITRUS("Citrice", List.of("bergamot", "lemon", "lime", "orange", "grapefruit", "mandarin", "tangerine", "yuzu",
            "citron", "citrus", "citruses", "petitgrain", "clementine", "kumquat", "pomelo", "verbena",
            "litsea", "graperfuit")),
    FRUITY("Fructate", List.of("apple", "pear", "peach", "apricot", "berry", "berries", "plum", "pineapple",
            "cherry", "fig", "coconut", "mango", "melon", "watermelon", "passionfruit", "lychee", "litchi", "grape",
            "pomegranate", "banana", "cassis", "currant", "quince", "nectarine", "guava", "papaya", "fruit",
            "fruits", "fruity", "rhubarb", "kiwi",
            "davana", "grapes", "rhuburb", "mirabelle", "pitahaya", "tamarind", "mangosteen")),
    SPICY("Condimentate", List.of("pepper", "cinnamon", "cardamom", "clove", "cloves", "ginger", "nutmeg",
            "saffron", "cumin", "anise", "coriander", "pimento", "spice", "spices", "spicy", "chili", "caraway",
            "paprika", "curry", "turmeric",
            "cassia", "fenugreek", "cardamon", "cinammon", "mace")),
    AROMATIC("Aromatice și proaspete", List.of("lavender", "mint", "peppermint", "spearmint", "sage", "rosemary",
            "basil", "thyme", "green", "aquatic", "marine", "sea", "ozonic", "water", "tea", "grass", "leaf",
            "leaves", "herb", "herbs", "aldehydes", "aldehyde", "calone", "cucumber", "artemisia", "tarragon",
            "fern", "eucalyptus", "juniper", "galbanum", "salt", "mate", "bamboo", "fresh", "ivy",
            "angelica", "watery", "herbal", "carrot", "myrtle", "hay", "seaweed", "cannabis", "mineral", "sand", "absinthe", "fennel", "metallic", "olive", "marjoram", "oregano", "ice", "laurels", "laurel", "shiso", "cactus", "calamus", "buchu", "mojito", "celery", "air", "camphor", "aloe", "bay", "aromatic", "algae", "dew", "ink")),
    WOODY("Lemnoase", List.of("cedar", "cedarwood", "sandalwood", "vetiver", "oud", "agarwood", "patchouli", "birch",
            "pine", "guaiac", "cypress", "wood", "woods", "woody", "oak", "moss", "oakmoss", "fir", "teak", "ebony",
            "papyrus", "cashmere", "driftwood", "hinoki", "tobacco",
            "woodsy", "cypriol", "nagarmotha", "vetyver", "amyris", "mahogany", "iso", "palo", "earthy", "cade", "priprioca", "sequoia", "soil", "jatamansi", "nard", "spruce", "sandal", "lorenox")),
    AMBER("Ambrate și rășinoase", List.of("amber", "benzoin", "labdanum", "incense", "olibanum", "frankincense",
            "myrrh", "resin", "resins", "opoponax", "styrax", "elemi", "balsam", "tolu", "copal", "smoke", "smoky",
            "cistus", "oriental", "powdery", "powder",
            "myrhh", "mastic", "lentisque", "balm", "balsamic", "copaiba", "copahu")),
    OTHER("Altele", List.of());

    private final String label;
    private final List<String> keywords;

    NoteFamily(String label, List<String> keywords) {
        this.label = label;
        this.keywords = keywords;
    }

    public String label() {
        return label;
    }

    public static NoteFamily of(String note) {
        String[] tokens = note.toLowerCase(Locale.ROOT).split("[^\\p{L}]+");
        for (NoteFamily family : values()) {
            for (String token : tokens) {
                if (!token.isEmpty() && family.matches(token)) {
                    return family;
                }
            }
        }
        return OTHER;
    }

    // Whole words, plus compounds ending in a keyword (raspberry, sandalwood, tuberose) and plurals.
    private boolean matches(String token) {
        String singular = token.length() > 4 && token.endsWith("s") ? token.substring(0, token.length() - 1) : token;
        for (String keyword : keywords) {
            for (String word : new String[] {token, singular}) {
                if (word.equals(keyword) || (keyword.length() >= 4 && word.endsWith(keyword))) {
                    return true;
                }
            }
        }
        return false;
    }
}
