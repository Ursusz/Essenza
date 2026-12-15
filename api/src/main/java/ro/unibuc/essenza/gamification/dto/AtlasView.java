package ro.unibuc.essenza.gamification.dto;

import java.util.List;

/** The notes atlas: every note of the catalog, grouped by family, with the ones the member discovered. */
public record AtlasView(int discovered, int total, List<Family> families) {

    public record Family(String family, String label, int discovered, int total, List<String> notes) {
    }
}
