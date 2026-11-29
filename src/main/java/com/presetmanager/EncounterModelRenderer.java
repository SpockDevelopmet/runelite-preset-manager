package com.presetmanager;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Comparator;
import net.runelite.api.Model;
import net.runelite.api.TextureProvider;

final class EncounterModelRenderer {
    private static final int SIZE = 224;
    private static final int PADDING = 8;
    private static final double YAW = Math.toRadians(24);
    private static final double PITCH = Math.toRadians(15);
    private static final Color[] PALETTE = makePalette();

    private EncounterModelRenderer() {}

    static BufferedImage render(Model model, TextureProvider textures) {
        int vertices = model.getVerticesCount();
        if (vertices == 0 || model.getFaceCount() == 0) {
            return null;
        }

        double[] x = new double[vertices];
        double[] y = new double[vertices];
        double[] z = new double[vertices];
        float[] vx = model.getVerticesX();
        float[] vy = model.getVerticesY();
        float[] vz = model.getVerticesZ();
        for (int i = 0; i < vertices; i++) {
            x[i] = vx[i] * Math.cos(YAW) + vz[i] * Math.sin(YAW);
            double rotatedZ = vz[i] * Math.cos(YAW) - vx[i] * Math.sin(YAW);
            y[i] = vy[i] * Math.cos(PITCH) - rotatedZ * Math.sin(PITCH);
            z[i] = rotatedZ * Math.cos(PITCH) + vy[i] * Math.sin(PITCH);
        }

        double minX = Arrays.stream(x).min().orElseThrow();
        double minY = Arrays.stream(y).min().orElseThrow();
        double spanX = Arrays.stream(x).max().orElseThrow() - minX;
        double spanY = Arrays.stream(y).max().orElseThrow() - minY;
        double scale = (SIZE - 2 * PADDING) / Math.max(1, Math.max(spanX, spanY));
        int width = (int) Math.ceil(spanX * scale) + 2 * PADDING;
        int height = (int) Math.ceil(spanY * scale) + 2 * PADDING;

        int[] a = model.getFaceIndices1();
        int[] b = model.getFaceIndices2();
        int[] c = model.getFaceIndices3();
        Integer[] order = new Integer[model.getFaceCount()];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.<Integer>comparingDouble(i -> z[a[i]] + z[b[i]] + z[c[i]]).reversed());

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Path2D triangle = new Path2D.Double();
            for (int face : order) {
                Color color = faceColor(model, textures, face);
                if (color == null) {
                    continue;
                }
                triangle.reset();
                triangle.moveTo(PADDING + (x[a[face]] - minX) * scale, PADDING + (y[a[face]] - minY) * scale);
                triangle.lineTo(PADDING + (x[b[face]] - minX) * scale, PADDING + (y[b[face]] - minY) * scale);
                triangle.lineTo(PADDING + (x[c[face]] - minX) * scale, PADDING + (y[c[face]] - minY) * scale);
                triangle.closePath();
                graphics.setColor(color);
                graphics.fill(triangle);
            }
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static Color faceColor(Model model, TextureProvider textures, int face) {
        int shade = model.getFaceColors3()[face];
        if (shade == -2) {
            return null;
        }
        short[] faceTextures = model.getFaceTextures();
        Color color;
        if (faceTextures != null && faceTextures[face] != -1 && textures != null) {
            int base = textures.getDefaultColor(faceTextures[face] & 0xffff);
            int lightness = Math.max(2, Math.min(126, (base & 127) * model.getFaceColors1()[face] / 128));
            color = PALETTE[base & 0xff80 | lightness];
        } else {
            color = PALETTE[model.getFaceColors1()[face] & 0xffff];
        }
        byte[] transparencies = model.getFaceTransparencies();
        if (transparencies == null || transparencies[face] == 0) {
            return color;
        }
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), 255 - (transparencies[face] & 255));
    }

    private static Color[] makePalette() {
        Color[] palette = new Color[65536];
        for (int value = 0; value < palette.length; value++) {
            double hue = ((value >>> 10) + 0.5) / 64;
            double saturation = ((value >>> 7 & 7) + 0.5) / 8;
            double lightness = (value & 127) / 128.0;
            double chroma = (1 - Math.abs(2 * lightness - 1)) * saturation;
            double offset = lightness - chroma / 2;
            palette[value] = new Color(channel(hue, chroma, offset, 0),
                channel(hue, chroma, offset, 8), channel(hue, chroma, offset, 4));
        }
        return palette;
    }

    private static float channel(double hue, double chroma, double offset, int shift) {
        double channel = (shift + hue * 12) % 12;
        return (float) (offset + chroma * Math.max(0, Math.min(1, Math.min(channel - 3, 9 - channel))));
    }
}
