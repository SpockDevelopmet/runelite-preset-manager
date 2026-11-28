package com.presetmanager;

import java.awt.image.BufferedImage;

/** Original gold-framed equipment preset grid, with highlighted loadout slots. */
final class PresetIcon {
    private static final String[] PIXELS = {
        "................",
        ".KKKKKKKKKKKKKK.",
        ".KGGGGGGGGGGGGK.",
        ".KGKKKKKKKKKKGK.",
        ".KGKSSKSSKSSKGK.",
        ".KGKSLKSLKSLKGK.",
        ".KGKKKKKKKKKKGK.",
        ".KGKYYKSSKSSKGK.",
        ".KGKYYKSLKSLKGK.",
        ".KGKKKKKKKKKKGK.",
        ".KGKSSKSSKYYKGK.",
        ".KGKSLKSLKYYKGK.",
        ".KGKKKKKKKKKKGK.",
        ".KGGGGGGGGGGGGK.",
        ".KKKKKKKKKKKKKK.",
        "................"
    };
    static BufferedImage create() {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++)
                image.setRGB(x, y, switch (PIXELS[y].charAt(x)) {
                    case 'K' -> 0xFF211B16;
                    case 'S' -> 0xFF8295A2;
                    case 'L' -> 0xFFE2E9EA;
                    case 'G' -> 0xFFB98535;
                    case 'Y' -> 0xFFFFD77A;
                    default -> 0;
                });
        return image;
    }
    private PresetIcon() {}
}
