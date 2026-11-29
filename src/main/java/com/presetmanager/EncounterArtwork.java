package com.presetmanager;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javax.inject.Inject;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.NPCComposition;
import net.runelite.client.callback.ClientThread;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class EncounterArtwork {
    private static final Logger LOG = LoggerFactory.getLogger(EncounterArtwork.class);
    private final Map<String, CompletableFuture<BufferedImage>> images = new HashMap<>();
    private final Client client;
    private final ClientThread clientThread;

    @Inject
    EncounterArtwork(Client client, ClientThread clientThread) {
        this.client = client;
        this.clientThread = clientThread;
    }

    void show(JLabel label, String encounterId, int size) {
        label.setIcon(null);
        Object request = new Object();
        label.putClientProperty(EncounterArtwork.class, request);
        CompletableFuture<BufferedImage> image = images.computeIfAbsent(encounterId, this::load);
        image.thenAccept(render -> SwingUtilities.invokeLater(() -> {
            if (render == null) {
                images.remove(encounterId, image);
            } else if (label.getClientProperty(EncounterArtwork.class) == request) {
                double scale = (double) size / Math.max(render.getWidth(), render.getHeight());
                label.setIcon(new ImageIcon(render.getScaledInstance(
                    Math.max(1, (int) Math.round(render.getWidth() * scale)),
                    Math.max(1, (int) Math.round(render.getHeight() * scale)), Image.SCALE_SMOOTH)));
            }
        }));
    }

    private CompletableFuture<BufferedImage> load(String encounterId) {
        CompletableFuture<BufferedImage> result = new CompletableFuture<>();
        clientThread.invokeLater(() -> {
            try {
                Model model = loadModel(encounterId);
                result.complete(model == null ? null : EncounterModelRenderer.render(model, client.getTextureProvider()));
            } catch (RuntimeException ex) {
                LOG.debug("Unable to render encounter {}", encounterId, ex);
                result.complete(null);
            }
        });
        return result;
    }

    private Model loadModel(String encounterId) {
        if ("wintertodt".equals(encounterId)) {
            return client.loadModel(EncounterModels.HOWLING_SNOW_STORM_MODEL);
        }
        Integer npcId = EncounterModels.npcId(encounterId);
        if (npcId == null) {
            return null;
        }
        NPCComposition npc = client.getNpcDefinition(npcId);
        int[] modelIds = npc.getModels();
        if (modelIds == null || modelIds.length == 0) {
            return null;
        }
        ModelData[] parts = new ModelData[modelIds.length];
        for (int i = 0; i < parts.length; i++) {
            parts[i] = client.loadModelData(modelIds[i]);
            if (parts[i] == null) {
                return null;
            }
        }
        ModelData data = parts.length == 1 ? parts[0] : client.mergeModels(parts);
        short[] from = npc.getColorToReplace();
        short[] to = npc.getColorToReplaceWith();
        if (from != null && to != null) {
            data = data.shallowCopy().cloneColors();
            for (int i = 0; i < Math.min(from.length, to.length); i++) {
                data.recolor(from[i], to[i]);
            }
        }
        return data.light();
    }
}
