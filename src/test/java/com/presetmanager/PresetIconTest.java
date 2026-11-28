package com.presetmanager;

import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;

public class PresetIconTest {
    @Test public void hasExpectedDimensionsAndTransparentCorners() {
        BufferedImage icon = PresetIcon.create();
        assertEquals(16, icon.getWidth());
        assertEquals(16, icon.getHeight());
        assertEquals(0, icon.getRGB(0, 0) >>> 24);
        assertEquals(0, icon.getRGB(15, 15) >>> 24);
    }

    @Test public void gridAndSelectedSlotsAreVisible() {
        BufferedImage icon = PresetIcon.create();
        assertEquals(0xFFB98535, icon.getRGB(2, 7));
        assertEquals(0xFFFFD77A, icon.getRGB(4, 8));
        assertEquals(0xFF8295A2, icon.getRGB(4, 4));
        assertEquals(0xFFE2E9EA, icon.getRGB(5, 5));
    }
}
