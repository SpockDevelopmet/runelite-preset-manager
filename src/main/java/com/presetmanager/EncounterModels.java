package com.presetmanager;

import java.util.Map;
import net.runelite.api.NpcID;

/** Representative in-game bosses for encounter groups and NPCs for individual entries. */
final class EncounterModels {
    private static final Map<String, Integer> NPC_IDS = Map.ofEntries(
        Map.entry("abyssal-demons", NpcID.ABYSSAL_DEMON),
        Map.entry("abyssal-sire", NpcID.ABYSSAL_SIRE),
        Map.entry("alchemical-hydra", NpcID.ALCHEMICAL_HYDRA),
        Map.entry("amoxliatl", NpcID.AMOXLIATL),
        Map.entry("araxxor", NpcID.ARAXXOR),
        Map.entry("artio", NpcID.ARTIO),
        Map.entry("barrows", NpcID.DHAROK_THE_WRETCHED),
        Map.entry("basilisk-knights", NpcID.BASILISK_KNIGHT),
        Map.entry("black-demons", NpcID.BLACK_DEMON),
        Map.entry("blood-moon", NpcID.BLOOD_MOON),
        Map.entry("bloodvelds", NpcID.BLOODVELD),
        Map.entry("blue-moon", NpcID.BLUE_MOON),
        Map.entry("brutal-black-dragons", NpcID.BRUTAL_BLACK_DRAGON),
        Map.entry("bryophyta", NpcID.BRYOPHYTA),
        Map.entry("callisto", NpcID.CALLISTO),
        Map.entry("calvar-ion", NpcID.CALVARION),
        Map.entry("cerberus", NpcID.CERBERUS),
        Map.entry("chambers-of-xeric", NpcID.GREAT_OLM),
        Map.entry("chaos-elemental", NpcID.CHAOS_ELEMENTAL),
        Map.entry("chaos-fanatic", NpcID.CHAOS_FANATIC),
        Map.entry("colosseum", NpcID.SOL_HEREDIT),
        Map.entry("commander-zilyana", NpcID.COMMANDER_ZILYANA),
        Map.entry("corporeal-beast", NpcID.CORPOREAL_BEAST),
        Map.entry("corrupted-gauntlet", NpcID.CORRUPTED_HUNLLEF),
        Map.entry("crazy-archaeologist", NpcID.CRAZY_ARCHAEOLOGIST),
        Map.entry("dagannoth-prime", NpcID.DAGANNOTH_PRIME),
        Map.entry("dagannoth-rex", NpcID.DAGANNOTH_REX),
        Map.entry("dagannoth-supreme", NpcID.DAGANNOTH_SUPREME),
        Map.entry("demonic-gorillas", NpcID.DEMONIC_GORILLA),
        Map.entry("deranged-archaeologist", NpcID.DERANGED_ARCHAEOLOGIST),
        Map.entry("doom-of-mokhaiotl", NpcID.DOOM_OF_MOKHAIOTL),
        Map.entry("duke-sucellus", NpcID.DUKE_SUCELLUS),
        Map.entry("dust-devils", NpcID.DUST_DEVIL),
        Map.entry("eclipse-moon", NpcID.ECLIPSE_MOON),
        Map.entry("fight-caves", NpcID.TZTOKJAD),
        Map.entry("gargoyles", NpcID.GARGOYLE),
        Map.entry("gauntlet", NpcID.CRYSTALLINE_HUNLLEF),
        Map.entry("general-graardor", NpcID.GENERAL_GRAARDOR),
        Map.entry("giant-mole", NpcID.GIANT_MOLE),
        Map.entry("greater-demons", NpcID.GREATER_DEMON),
        Map.entry("grotesque-guardians", NpcID.DUSK),
        Map.entry("hespori", NpcID.HESPORI),
        Map.entry("hueycoatl", NpcID.THE_HUEYCOATL),
        Map.entry("inferno", NpcID.TZKALZUK),
        Map.entry("k-ril-tsutsaroth", NpcID.KRIL_TSUTSAROTH),
        Map.entry("kalphite-queen", NpcID.KALPHITE_QUEEN_963),
        Map.entry("king-black-dragon", NpcID.KING_BLACK_DRAGON),
        Map.entry("kraken", NpcID.KRAKEN),
        Map.entry("kree-arra", NpcID.KREEARRA),
        Map.entry("kurasks", NpcID.KURASK),
        Map.entry("mimic", NpcID.THE_MIMIC),
        Map.entry("moons-of-peril", NpcID.ECLIPSE_MOON),
        Map.entry("nechryaels", NpcID.NECHRYAEL),
        Map.entry("nex", NpcID.NEX),
        Map.entry("nightmare", NpcID.THE_NIGHTMARE_9425),
        Map.entry("obor", NpcID.OBOR),
        Map.entry("phantom-muspah", NpcID.PHANTOM_MUSPAH),
        Map.entry("phosani-s-nightmare", NpcID.PHOSANIS_NIGHTMARE_9416),
        Map.entry("royal-titans", NpcID.BRANDA_THE_FIRE_QUEEN),
        Map.entry("rune-dragons", NpcID.RUNE_DRAGON),
        Map.entry("sarachnis", NpcID.SARACHNIS),
        Map.entry("scorpia", NpcID.SCORPIA),
        Map.entry("scurrius", NpcID.SCURRIUS),
        Map.entry("skotizo", NpcID.SKOTIZO),
        Map.entry("sol-heredit", NpcID.SOL_HEREDIT),
        Map.entry("spindel", NpcID.SPINDEL),
        Map.entry("tempoross", NpcID.TEMPOROSS_10574),
        Map.entry("the-leviathan", NpcID.THE_LEVIATHAN),
        Map.entry("the-whisperer", NpcID.THE_WHISPERER),
        Map.entry("theatre-of-blood", NpcID.VERZIK_VITUR_8370),
        Map.entry("tombs-of-amascut", NpcID.ELIDINIS_WARDEN),
        Map.entry("tormented-demons", NpcID.TORMENTED_DEMON),
        Map.entry("tztok-jad", NpcID.TZTOKJAD),
        Map.entry("vardorvis", NpcID.VARDORVIS),
        Map.entry("venenatis", NpcID.VENENATIS),
        Map.entry("vet-ion", NpcID.VETION),
        Map.entry("vorkath", NpcID.VORKATH_8059),
        Map.entry("yama", NpcID.YAMA_14176),
        Map.entry("zalcano", NpcID.ZALCANO),
        Map.entry("zulrah", NpcID.ZULRAH)
    );

    // Model referenced by the Howling Snow Storm scenery definition (object 29308).
    static final int HOWLING_SNOW_STORM_MODEL = 32247;

    private EncounterModels() {}

    static Integer npcId(String encounterId) {
        return NPC_IDS.get(encounterId);
    }
}
