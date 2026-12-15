package ro.unibuc.essenza.gamification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NoteFamilyTest {

    @Test
    void classifiesCatalogNotesByKeyword() {
        assertThat(NoteFamily.of("calabrian bergamot")).isEqualTo(NoteFamily.CITRUS);
        assertThat(NoteFamily.of("orange blossom")).isEqualTo(NoteFamily.FLORAL);
        assertThat(NoteFamily.of("tuberose")).isEqualTo(NoteFamily.FLORAL);
        assertThat(NoteFamily.of("sandalwood")).isEqualTo(NoteFamily.WOODY);
        assertThat(NoteFamily.of("ambroxan")).isEqualTo(NoteFamily.MUSKY);
        assertThat(NoteFamily.of("amber")).isEqualTo(NoteFamily.AMBER);
        assertThat(NoteFamily.of("raspberry")).isEqualTo(NoteFamily.FRUITY);
        assertThat(NoteFamily.of("pink pepper")).isEqualTo(NoteFamily.SPICY);
        assertThat(NoteFamily.of("rosemary")).isEqualTo(NoteFamily.AROMATIC);
        assertThat(NoteFamily.of("tonka bean")).isEqualTo(NoteFamily.GOURMAND);
        assertThat(NoteFamily.of("mystery accord")).isEqualTo(NoteFamily.OTHER);
    }
}
