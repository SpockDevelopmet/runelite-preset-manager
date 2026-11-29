package com.presetmanager;

import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class RecommendationCatalogTest {
    private RecommendationCatalog.Encounter encounter(String id) {
        return RecommendationCatalog.encounters().stream().filter(e -> id.equals(e.id))
            .findFirst().orElseThrow(() -> new AssertionError("Missing encounter: " + id));
    }

    @Test public void expandedCatalogContainsDukeAndSupportsUncuratedEncounters() {
        RecommendationCatalog.Encounter duke = encounter("duke-sucellus");
        assertEquals("Duke Sucellus", duke.name);
        assertNotNull(RecommendationCatalog.visible(duke, java.util.Collections.emptySet()));
        assertTrue(RecommendationCatalog.encounters().size() > 60);
    }

    @Test public void curatedRaidRecommendationsRemainAvailable() {
        assertEquals(2, encounter("theatre-of-blood").recommendations.size());
        assertEquals(2, encounter("chambers-of-xeric").recommendations.size());
        assertEquals(2, encounter("tombs-of-amascut").recommendations.size());
    }

    @Test public void dismissalsAreEncounterSpecific() {
        RecommendationCatalog.Encounter tob = encounter("theatre-of-blood");
        RecommendationCatalog.Encounter inferno = encounter("inferno");
        Set<String> dismissed = new HashSet<>();
        dismissed.add(RecommendationCatalog.key(tob.id, "tile-indicators"));
        assertEquals(1, RecommendationCatalog.visible(tob, dismissed).size());
        assertEquals(1, RecommendationCatalog.visible(inferno, dismissed).size());
    }

    @Test public void dismissalsRoundTrip() {
        Set<String> dismissed = new HashSet<>();
        dismissed.add("theatre-of-blood:tile-indicators");
        dismissed.add("inferno:tile-indicators");
        assertEquals(dismissed, RecommendationCatalog.parseDismissals(
            RecommendationCatalog.serializeDismissals(dismissed)));
    }

    @Test public void encounterIdsAreUnique() {
        Set<String> ids = new HashSet<>();
        for (RecommendationCatalog.Encounter encounter : RecommendationCatalog.encounters()) {
            assertTrue("Duplicate encounter: " + encounter.id, ids.add(encounter.id));
            assertNotNull(encounter.recommendations);
            assertFalse(encounter.name.trim().isEmpty());
            assertTrue(encounter.id.matches("[a-z0-9-]+"));
            Set<String> recommendationIds = new HashSet<>();
            for (RecommendationCatalog.Recommendation recommendation : encounter.recommendations) {
                assertTrue("Duplicate suggestion: " + recommendation.id,
                    recommendationIds.add(recommendation.id));
            }
        }
    }

    @Test public void everyNpcEncounterHasAModelMapping() {
        for (RecommendationCatalog.Encounter encounter : RecommendationCatalog.encounters()) {
            if (!"wintertodt".equals(encounter.id)) {
                assertNotNull(encounter.id, EncounterModels.npcId(encounter.id));
            }
        }
    }

    @Test public void dismissingOneEncounterDoesNotHideAnother() {
        Set<String> dismissed = new HashSet<>();
        dismissed.add(RecommendationCatalog.key("theatre-of-blood", "ground-markers"));
        RecommendationCatalog.Encounter chambers = RecommendationCatalog.encounters().stream()
            .filter(e -> "chambers-of-xeric".equals(e.id)).findFirst().get();
        assertEquals(2, RecommendationCatalog.visible(chambers, dismissed).size());
    }

    @Test public void invalidDismissalEntriesAreIgnored() {
        assertEquals(1, RecommendationCatalog.parseDismissals(
            "theatre-of-blood:tile-indicators\n../invalid\n").size());
    }
}
