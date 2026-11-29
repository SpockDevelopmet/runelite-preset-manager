package com.presetmanager;

import java.awt.image.BufferedImage;
import java.lang.reflect.Proxy;
import java.util.Map;
import net.runelite.api.Model;
import org.junit.Test;
import static org.junit.Assert.*;

public class EncounterModelRendererTest {
    @Test
    public void rendersModelGeometryOnATransparentBackground() {
        Map<String, Object> geometry = Map.ofEntries(
            Map.entry("getVerticesCount", 3),
            Map.entry("getFaceCount", 1),
            Map.entry("getVerticesX", new float[]{-50, 50, 0}),
            Map.entry("getVerticesY", new float[]{0, 0, -75}),
            Map.entry("getVerticesZ", new float[]{0, 0, 0}),
            Map.entry("getFaceIndices1", new int[]{0}),
            Map.entry("getFaceIndices2", new int[]{1}),
            Map.entry("getFaceIndices3", new int[]{2}),
            Map.entry("getFaceColors1", new int[]{12345}),
            Map.entry("getFaceColors3", new int[]{-1})
        );
        Model model = (Model) Proxy.newProxyInstance(Model.class.getClassLoader(),
            new Class<?>[]{Model.class}, (instance, method, args) -> geometry.get(method.getName()));

        BufferedImage image = EncounterModelRenderer.render(model, null);

        assertEquals(224, image.getWidth());
        assertEquals(0, image.getRGB(0, 0) >>> 24);
        assertEquals(255, image.getRGB(image.getWidth() / 2, image.getHeight() / 2) >>> 24);
    }
}
