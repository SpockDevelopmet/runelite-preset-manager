package com.presetmanager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.PluginPanel;

/**
 * Selective configuration and plugin presets.
 * Work in progress: requires build and Plugin Hub API validation.
 */
@PluginDescriptor(name = "Preset Manager", description = "Selective RuneLite configuration presets",
    tags = {"presets", "pvm", "profiles"})
public class PresetManagerPlugin extends Plugin {
    private static final String GROUP = "selectivepresetmanager";
    private static final String PRESETS = "presets";
    private static final String RECOVERY = "recovery";
    private static final String ACTIVE = "active";
    private static final String DISMISSED = "dismissedRecommendations";
    private static final int MAX_PRESETS = 250;
    private static final int MAX_SETTINGS = 300;
    private final Gson gson = new GsonBuilder().serializeNulls().create();
    private final Type presetType = new TypeToken<List<Preset>>() {}.getType();
    private final Type recoveryType = new TypeToken<Map<String, String>>() {}.getType();
    @Inject private ConfigManager config;
    @Inject private ClientToolbar toolbar;
    @Inject private PluginManager pluginManager;
    @Inject private net.runelite.client.game.ItemManager itemManager;
    private List<Preset> presets = new ArrayList<>();
    private Map<String, String> recovery;
    private String active;
    private final Map<Plugin, Boolean> sessionPlugins = new LinkedHashMap<>();
    private Preset sessionPreset;
    private static final String PLUGIN_RECOVERY = "pluginRecovery";
    private final Set<String> pendingPluginRecovery = new java.util.LinkedHashSet<>();
    private boolean pluginRecoveryCorrupt;
    private void savePluginRecovery() {
        if (pendingPluginRecovery.isEmpty()) config.unsetConfiguration(GROUP, PLUGIN_RECOVERY);
        else config.setConfiguration(GROUP, PLUGIN_RECOVERY, gson.toJson(pendingPluginRecovery));
    }
    private void recoverPlugins() {
        if (pluginRecoveryCorrupt) throw new IllegalStateException("Plugin recovery data is damaged");
        for (String id : new ArrayList<>(pendingPluginRecovery)) {
            Plugin target = pluginManager.getPlugins().stream().filter(x -> x != this && x.getClass().getName().equals(id)).findFirst().orElseThrow(() -> new IllegalStateException("Missing plugin: " + id));
            try {
                pluginManager.setPluginEnabled(target, false);
                if (pluginManager.isPluginActive(target)) pluginManager.stopPlugin(target);
                if (pluginManager.isPluginActive(target) || pluginManager.isPluginEnabled(target)) throw new IllegalStateException("Plugin remains enabled");
                pendingPluginRecovery.remove(id);
                savePluginRecovery();
            } catch (Exception ex) { throw new IllegalStateException("Recovery failed: " + id, ex); }
        }
        sessionPlugins.clear();
        sessionPreset = null;
    }

    private void togglePlugins(Preset p) {
        if (presetsCorrupt || recoveryCorrupt || recovery != null) throw new IllegalStateException("Resolve saved configuration recovery first");
        if (sessionPreset == p) { restorePlugins(); return; }
        if (pluginRecoveryCorrupt || !pendingPluginRecovery.isEmpty()) throw new IllegalStateException("Restore previous plugin states first");
        if (sessionPreset != null || !sessionPlugins.isEmpty()) throw new IllegalStateException("Turn off the active preset first");
        if (p.pluginClasses == null || p.pluginClasses.isEmpty()) throw new IllegalArgumentException("Add plugins first");
        List<Plugin> targets = new ArrayList<>();
        for (String name : p.pluginClasses) {
            Plugin target = pluginManager.getPlugins().stream().filter(x -> x.getClass().getName().equals(name) && x != this).findFirst().orElseThrow(() -> new IllegalStateException("Missing plugin: " + name));
            if (!targets.contains(target)) targets.add(target);
        }
        for (Plugin target : targets) for (Plugin conflict : pluginManager.conflictsForPlugin(target)) {
            if (targets.contains(conflict) || pluginManager.isPluginEnabled(conflict) || pluginManager.isPluginActive(conflict)) throw new IllegalStateException("Conflicting plugin: " + conflict.getClass().getSimpleName());
        }
        try {
            for (Plugin target : targets) {
                if (pluginManager.isPluginEnabled(target) != pluginManager.isPluginActive(target)) throw new IllegalStateException("Plugin state mismatch: " + target.getClass().getSimpleName());
                if (pluginManager.isPluginActive(target)) continue;
                pendingPluginRecovery.add(target.getClass().getName());
                savePluginRecovery();
                sessionPlugins.put(target, false);
                pluginManager.setPluginEnabled(target, true);
                pluginManager.startPlugin(target);
                if (!pluginManager.isPluginActive(target)) throw new IllegalStateException("Plugin failed to start");
            }
            sessionPreset = p;
        } catch (Exception ex) {
            try { restorePlugins(); } catch (RuntimeException rollback) { ex.addSuppressed(rollback); }
            throw new IllegalStateException("Activation failed: " + ex.getMessage(), ex);
        }
    }
    private void restorePlugins() {
        List<Plugin> changed = new ArrayList<>(sessionPlugins.keySet());
        java.util.Collections.reverse(changed);
        for (Plugin plugin : changed) {
            try {
                pluginManager.setPluginEnabled(plugin, false);
                if (pluginManager.isPluginActive(plugin)) pluginManager.stopPlugin(plugin);
                if (pluginManager.isPluginActive(plugin) || pluginManager.isPluginEnabled(plugin)) throw new IllegalStateException("Plugin remains enabled");
                pendingPluginRecovery.remove(plugin.getClass().getName());
                savePluginRecovery();
                sessionPlugins.remove(plugin);
            } catch (Exception ex) { throw new IllegalStateException("Could not restore plugin: " + plugin.getClass().getSimpleName(), ex); }
        }
        sessionPreset = null;
    }
    private boolean recoveryCorrupt;
    private boolean presetsCorrupt;
    private Set<String> dismissedRecommendations = new HashSet<>();
    private NavigationButton navigation;
    private ManagerPanel panel;

    @Override protected void startUp() {
        pendingPluginRecovery.clear();
        pluginRecoveryCorrupt = false;
        String pluginSnapshot = config.getConfiguration(GROUP, PLUGIN_RECOVERY);
        if (pluginSnapshot != null) {
            try {
                List<String> ids = gson.fromJson(pluginSnapshot, new TypeToken<List<String>>() {}.getType());
                if (ids == null || ids.size() > 1000 || ids.stream().anyMatch(id -> id == null || !id.matches("[a-zA-Z0-9_.$]+") || id.equals(getClass().getName()))) throw new IllegalArgumentException("Invalid plugin recovery");
                pendingPluginRecovery.addAll(ids);
            } catch (RuntimeException ex) { pluginRecoveryCorrupt = true; }
        }
        dismissedRecommendations = RecommendationCatalog.parseDismissals(config.getConfiguration(GROUP, DISMISSED));
        String saved = config.getConfiguration(GROUP, PRESETS);
        if (saved != null) {
            try {
                List<Preset> parsed = gson.fromJson(saved, presetType);
                validateList(parsed);
                presets = parsed;
            } catch (RuntimeException ignored) {
                // Keep corrupt storage intact for manual recovery; never overwrite it automatically.
                presets = new ArrayList<>();
                presetsCorrupt = true;
            }
        }
        String pending = config.getConfiguration(GROUP, RECOVERY);
        if (pending != null) {
            try {
                recovery = gson.fromJson(pending, recoveryType);
                if (recovery == null) throw new IllegalArgumentException("Invalid recovery snapshot");
                for (String key : recovery.keySet()) splitKey(key);
                active = config.getConfiguration(GROUP, ACTIVE);
            } catch (RuntimeException ex) {
                // Block new activations if recovery data is damaged.
                recovery = null;
                recoveryCorrupt = true;
                active = "Recovery needs attention";
            }
        }
        SwingUtilities.invokeLater(() -> {
            panel = new ManagerPanel();
            BufferedImage icon = PresetIcon.create();
            navigation = NavigationButton.builder().tooltip("Preset Manager").icon(icon)
                .priority(7).panel(panel).build();
            toolbar.addNavigation(navigation);
        });
    }

    @Override protected void shutDown() {
        if (navigation != null) {
            NavigationButton button = navigation;
            SwingUtilities.invokeLater(() -> toolbar.removeNavigation(button));
        }
    }

    private static String joined(String group, String key) { return group + "\u0000" + key; }

    private static String[] splitKey(String value) {
        if (value == null) throw new IllegalArgumentException("Invalid recovery key");
        int separator = value.indexOf('\u0000');
        if (separator <= 0 || separator == value.length() - 1
            || value.indexOf('\u0000', separator + 1) >= 0)
            throw new IllegalArgumentException("Invalid recovery key");
        String group = value.substring(0, separator);
        String key = value.substring(separator + 1);
        if (GROUP.equals(group)) throw new IllegalArgumentException("Protected recovery key");
        return new String[] { group, key };
    }

    private static void validatePreset(Preset preset) {
        if (preset == null || preset.name == null || preset.name.trim().isEmpty()
            || preset.name.length() > 100 || preset.tag == null || preset.tag.length() > 100
            || preset.settings == null || preset.settings.size() > MAX_SETTINGS)
            throw new IllegalArgumentException("Invalid preset metadata");
        Set<String> seen = new HashSet<>();
        for (Setting s : preset.settings) {
            if (s == null || s.group == null || s.key == null || s.group.trim().isEmpty()
                || s.key.trim().isEmpty() || s.group.indexOf('\u0000') >= 0
                || s.key.indexOf('\u0000') >= 0 || GROUP.equals(s.group)
                || !seen.add(joined(s.group, s.key)))
                throw new IllegalArgumentException("Invalid, duplicate or protected setting");
        }
    }

    private static void validateList(List<Preset> list) {
        if (list == null || list.size() > MAX_PRESETS)
            throw new IllegalArgumentException("Invalid preset collection");
        for (Preset p : list) validatePreset(p);
    }

    private void persist() {
        if (presetsCorrupt) throw new IllegalStateException("Saved presets are damaged; refusing to overwrite them");
        config.setConfiguration(GROUP, PRESETS, gson.toJson(presets));
    }

    private void activate(Preset preset) {
        validatePreset(preset);
        if (preset.settings.isEmpty()) throw new IllegalArgumentException("Preset has no settings");
        if (presetsCorrupt) throw new IllegalStateException("Saved presets are damaged; activation is blocked");
        if (recoveryCorrupt) throw new IllegalStateException("Recovery snapshot is damaged. Back up your RuneLite configuration before changing anything.");
        if (recovery != null) throw new IllegalStateException("Restore settings first");
        Map<String, String> snapshot = new LinkedHashMap<>();
        for (Setting s : preset.settings)
            snapshot.put(joined(s.group, s.key), config.getConfiguration(s.group, s.key));
        config.setConfiguration(GROUP, RECOVERY, gson.toJson(snapshot));
        config.setConfiguration(GROUP, ACTIVE, preset.name);
        recovery = snapshot;
        active = preset.name;
        try {
            for (Setting s : preset.settings) write(s.group, s.key, s.value);
        } catch (RuntimeException ex) {
            try { restore(); } catch (RuntimeException restoreError) { ex.addSuppressed(restoreError); }
            throw ex;
        }
    }

    private void write(String group, String key, String value) {
        if (value == null) config.unsetConfiguration(group, key);
        else config.setConfiguration(group, key, value);
    }

    private void restore() {
        if (recoveryCorrupt) throw new IllegalStateException("Recovery snapshot is damaged; refusing to discard it");
        if (recovery == null) return;
        // Validate the complete snapshot before touching any configuration values.
        for (String key : recovery.keySet()) splitKey(key);
        for (Map.Entry<String, String> entry : recovery.entrySet()) {
            String[] parts = splitKey(entry.getKey());
            write(parts[0], parts[1], entry.getValue());
        }
        config.unsetConfiguration(GROUP, RECOVERY);
        config.unsetConfiguration(GROUP, ACTIVE);
        recovery = null;
        active = null;
    }

    private void exportPresets() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("runelite-presets.json"));
        if (chooser.showSaveDialog(panel) != JFileChooser.APPROVE_OPTION) return;
        try {
            Path path = chooser.getSelectedFile().toPath();
            if (Files.exists(path) && JOptionPane.showConfirmDialog(panel,
                "Overwrite this file?", "Export", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            Files.write(path, gson.toJson(presets).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { panel.error(e.getMessage()); }
    }

    private void importPresets() {
        if (sessionPreset != null || !sessionPlugins.isEmpty()) { panel.error("Turn off the active preset before importing"); return; }
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(panel) != JFileChooser.APPROVE_OPTION) return;
        try {
            Path path = chooser.getSelectedFile().toPath();
            if (Files.size(path) > 1024 * 1024) throw new IllegalArgumentException("File exceeds 1 MB");
            List<Preset> incoming = gson.fromJson(
                new String(Files.readAllBytes(path), StandardCharsets.UTF_8), presetType);
            validateList(incoming);
            if (presetsCorrupt) throw new IllegalStateException("Saved presets are damaged; back up your configuration before importing");
            if (JOptionPane.showConfirmDialog(panel,
                "Replace " + presets.size() + " presets with " + incoming.size()
                + " imported presets? Only import trusted files. Settings will not be applied.",
                "Import", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            List<Preset> previous = presets;
            presets = incoming;
            try {
                persist();
            } catch (RuntimeException ex) {
                presets = previous;
                throw ex;
            }
            panel.refresh();
        } catch (Exception e) { panel.error(e.getMessage()); }
    }

    private static final class Setting {
        String group, key, value;
        Setting(String group, String key, String value) {
            this.group = group; this.key = key; this.value = value;
        }
        @Override public String toString() { return group + "." + key + " = " + value; }
    }

    private static final class Preset {
        String name, tag;
        List<Setting> settings = new ArrayList<>();
        List<String> pluginClasses = new ArrayList<>();
        Preset(String name, String tag) { this.name = name; this.tag = tag; }
        @Override public String toString() { return name + " [" + tag + "]"; }
    }

    private final class ManagerPanel extends PluginPanel {
        private final JComboBox<Preset> picker = new JComboBox<>();
        private final JLabel status = new JLabel();
        private final JPanel cards = new SidebarColumn();
        private Preset expanded;
        private JButton browseAction, renameAction, duplicateAction, deleteAction;
        private final JLabel bossArtwork = new JLabel();
        private final JComboBox<RecommendationCatalog.Encounter> encounterPicker = new JComboBox<>();
        private final JTextField presetSearch = new JTextField();
        private final JTextField encounterSearch = new JTextField();
        private final JPanel recommendationRows = new SidebarColumn();
        ManagerPanel() {
            super(false);
            setLayout(new BorderLayout(6, 6));
            JPanel controls = new SidebarColumn();
            controls.add(new JLabel("SELECTIVE PRESETS"));
            presetSearch.setToolTipText("Filter your saved presets by name or tag");
            presetSearch.putClientProperty("JTextField.placeholderText", "Search my presets");
            presetSearch.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                public void insertUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
                public void removeUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
                public void changedUpdate(javax.swing.event.DocumentEvent e) { refresh(); }
            });
            controls.add(presetSearch);
            controls.add(cards);
            JButton create = new JButton("Create preset");
            create.addActionListener(e -> {
                JTextField name = new JTextField();
                JTextField tag = new JTextField("Bossing");
                JPanel form = new JPanel(new GridLayout(0, 1));
                form.add(new JLabel("Name")); form.add(name);
                form.add(new JLabel("Tag")); form.add(tag);
                if (JOptionPane.showConfirmDialog(this, form, "New preset",
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                if (presets.size() >= MAX_PRESETS) { error("Preset limit reached"); return; }
                Preset p = new Preset(name.getText().trim(), tag.getText().trim());
                try { validatePreset(p); presets.add(p); persist(); refresh(); picker.setSelectedItem(p); }
                catch (RuntimeException ex) { presets.remove(p); error(ex.getMessage()); }
            });
            controls.add(create);
            JButton rename = new JButton("Rename / change tag");
            rename.addActionListener(e -> {
                Preset p = (Preset) picker.getSelectedItem();
                if (p == null) return;
                JTextField name = new JTextField(p.name);
                JTextField tag = new JTextField(p.tag);
                JPanel form = new JPanel(new GridLayout(0, 1));
                form.add(new JLabel("Name")); form.add(name);
                form.add(new JLabel("Tag")); form.add(tag);
                if (JOptionPane.showConfirmDialog(this, form, "Edit preset",
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                String oldName = p.name, oldTag = p.tag;
                p.name = name.getText().trim();
                p.tag = tag.getText().trim();
                try { validatePreset(p); persist(); refresh(); picker.setSelectedItem(p); }
                catch (RuntimeException ex) {
                    p.name = oldName; p.tag = oldTag; error(ex.getMessage());
                }
            });
            JButton duplicate = new JButton("Duplicate preset");
            duplicate.addActionListener(e -> {
                Preset original = (Preset) picker.getSelectedItem();
                if (original == null) return;
                if (presets.size() >= MAX_PRESETS) { error("Preset limit reached"); return; }
                String name = JOptionPane.showInputDialog(this, "Name for copy", original.name + " copy");
                if (name == null) return;
                Preset copy = new Preset(name.trim(), original.tag);
                if (original.pluginClasses != null) copy.pluginClasses.addAll(original.pluginClasses);
                for (Setting setting : original.settings)
                    copy.settings.add(new Setting(setting.group, setting.key, setting.value));
                try { validatePreset(copy); presets.add(copy); persist(); refresh(); picker.setSelectedItem(copy); }
                catch (RuntimeException ex) { presets.remove(copy); error(ex.getMessage()); }
            });
            JButton add = new JButton("Add setting");
            add.addActionListener(e -> {
                Preset p = (Preset) picker.getSelectedItem();
                if (p == null) return;
                JTextField group = new JTextField();
                JTextField key = new JTextField();
                JTextField value = new JTextField();
                JPanel form = new JPanel(new GridLayout(0, 1));
                form.add(new JLabel("Configuration group")); form.add(group);
                form.add(new JLabel("Configuration key")); form.add(key);
                form.add(new JLabel("Raw value")); form.add(value);
                if (JOptionPane.showConfirmDialog(this, form, "Add setting",
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
                Setting setting = new Setting(group.getText().trim(), key.getText().trim(), value.getText());
                p.settings.add(setting);
                try { validatePreset(p); persist(); refresh(); picker.setSelectedItem(p); }
                catch (RuntimeException ex) { p.settings.remove(setting); error(ex.getMessage()); }
            });
            JButton browse = new JButton("Add plugins");
            browse.addActionListener(e -> {
                Preset p = (Preset) picker.getSelectedItem();
                if (p == null) { error("Create or select a preset first."); return; }
                if (sessionPreset == p) { error("Turn off this preset before editing"); return; }
                java.util.List<Plugin> candidates = new ArrayList<>(pluginManager.getPlugins());
                candidates.removeIf(candidate -> candidate == PresetManagerPlugin.this
                    || candidate.getClass().getAnnotation(PluginDescriptor.class) == null);
                candidates.sort(java.util.Comparator.comparing(candidate ->
                    candidate.getClass().getAnnotation(PluginDescriptor.class).name(),
                    String.CASE_INSENSITIVE_ORDER));
                JPanel list = new JPanel();
                list.setLayout(new javax.swing.BoxLayout(list, javax.swing.BoxLayout.Y_AXIS));
                java.util.List<javax.swing.JCheckBox> choices = new ArrayList<>();
                for (Plugin candidate : candidates) {
                    javax.swing.JCheckBox choice = new javax.swing.JCheckBox(
                        candidate.getClass().getAnnotation(PluginDescriptor.class).name());
                    choice.setSelected(p.pluginClasses != null && p.pluginClasses.contains(candidate.getClass().getName()));
                    choices.add(choice);
                    list.add(choice);
                }
                JScrollPane scroll = new JScrollPane(list);
                scroll.setPreferredSize(new java.awt.Dimension(320, 360));
                JTextField search = new JTextField();
                search.putClientProperty("JTextField.placeholderText", "Search plugins");
                Runnable filter = () -> {
                    String query = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
                    for (javax.swing.JCheckBox choice : choices)
                        choice.setVisible(choice.getText().toLowerCase(java.util.Locale.ROOT).contains(query));
                    list.revalidate();
                    list.repaint();
                };
                search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                    public void insertUpdate(javax.swing.event.DocumentEvent e) { filter.run(); }
                    public void removeUpdate(javax.swing.event.DocumentEvent e) { filter.run(); }
                    public void changedUpdate(javax.swing.event.DocumentEvent e) { filter.run(); }
                });
                JPanel editor = new JPanel(new BorderLayout(6, 6));
                editor.add(search, BorderLayout.NORTH);
                editor.add(scroll, BorderLayout.CENTER);
                JLabel selectionCount = new JLabel();
                JPanel selectedRows = new SidebarColumn();
                JScrollPane selectedScroll = new JScrollPane(selectedRows);
                selectedScroll.setPreferredSize(new java.awt.Dimension(320, 120));
                selectedScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
                JPanel selectedSection = new JPanel(new BorderLayout(0, 4));
                selectedSection.add(selectionCount, BorderLayout.NORTH);
                selectedSection.add(selectedScroll, BorderLayout.CENTER);
                Runnable updateCount = () -> {
                    long count = choices.stream().filter(javax.swing.JCheckBox::isSelected).count();
                    selectedRows.removeAll();
                    for (int i = 0; i < choices.size(); i++) {
                        javax.swing.JCheckBox choice = choices.get(i);
                        if (!choice.isSelected()) continue;
                        JPanel row = new JPanel(new BorderLayout(4, 0));
                        row.add(new JLabel(choice.getText()), BorderLayout.CENTER);
                        JButton remove = new JButton("×");
                        remove.setToolTipText("Remove " + choice.getText());
                        remove.addActionListener(event -> choice.setSelected(false));
                        row.add(remove, BorderLayout.EAST);
                        selectedRows.add(row);
                    }
                    selectionCount.setText("SELECTED PLUGINS (" + count + ")");
                    selectionCount.setForeground(SidebarStyle.GOLD);
                    if (count == 0) selectedRows.add(new JLabel("No installed plugins selected"));
                    selectedRows.revalidate();
                    selectedRows.repaint();
                };
                for (javax.swing.JCheckBox choice : choices) choice.addItemListener(event -> updateCount.run());
                updateCount.run();
                scroll.setPreferredSize(new java.awt.Dimension(320, 240));
                editor.add(selectedSection, BorderLayout.SOUTH);
                SidebarStyle.apply(editor);
                if (JOptionPane.showOptionDialog(this, editor, "Manage plugins: " + p.name,
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                    new Object[]{"Save", "Cancel"}, "Save") != 0) return;
                List<String> previous = p.pluginClasses == null ? new ArrayList<>() : new ArrayList<>(p.pluginClasses);
                p.pluginClasses = new ArrayList<>(previous);
                for (Plugin candidate : candidates) p.pluginClasses.remove(candidate.getClass().getName());
                for (int i = 0; i < choices.size(); i++) {
                    String id = candidates.get(i).getClass().getName();
                    if (choices.get(i).isSelected() && !p.pluginClasses.contains(id)) p.pluginClasses.add(id);
                }
                try {
                    persist();
                    refreshCards();
                } catch (RuntimeException ex) { p.pluginClasses = previous; error(ex.getMessage()); }
            });
            JButton capture = new JButton("Capture current value");
            capture.addActionListener(e -> {
                Preset p = (Preset) picker.getSelectedItem();
                if (p == null || p.settings.isEmpty()) return;
                Object chosen = JOptionPane.showInputDialog(this, "Capture the current RuneLite value for:",
                    "Capture setting", JOptionPane.PLAIN_MESSAGE, null, p.settings.toArray(), null);
                if (!(chosen instanceof Setting)) return;
                Setting setting = (Setting) chosen;
                String current = config.getConfiguration(setting.group, setting.key);
                if (current == null && JOptionPane.showConfirmDialog(this,
                    "This setting is currently unset. Save an unset value?",
                    "Capture", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
                String previous = setting.value;
                setting.value = current;
                try { persist(); }
                catch (RuntimeException ex) { setting.value = previous; error(ex.getMessage()); }
            });
            JButton removeSetting = new JButton("Remove saved setting");
            removeSetting.addActionListener(e -> {
                Preset p = (Preset) picker.getSelectedItem();
                if (p == null || p.settings.isEmpty()) return;
                Object selected = JOptionPane.showInputDialog(this, "Select setting",
                    "Remove setting", JOptionPane.PLAIN_MESSAGE, null, p.settings.toArray(), null);
                if (selected != null && JOptionPane.showConfirmDialog(this, "Remove setting?",
                    "Confirm", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                    p.settings.remove(selected);
                    try { persist(); } catch (RuntimeException ex) { p.settings.add((Setting) selected); error(ex.getMessage()); }
                }
            });
            JButton edit = new JButton("Edit saved setting");
            edit.addActionListener(e -> {
                Preset p = (Preset) picker.getSelectedItem();
                if (p == null || p.settings.isEmpty()) return;
                Object selected = JOptionPane.showInputDialog(this, "Choose a setting",
                    "Edit setting", JOptionPane.PLAIN_MESSAGE, null, p.settings.toArray(), null);
                if (!(selected instanceof Setting)) return;
                Setting original = (Setting) selected;
                JTextField value = new JTextField(original.value == null ? "" : original.value);
                int choice = JOptionPane.showConfirmDialog(this, value,
                    "New value (leave blank for empty string)", JOptionPane.OK_CANCEL_OPTION);
                if (choice != JOptionPane.OK_OPTION) return;
                String previous = original.value;
                original.value = value.getText();
                try { validatePreset(p); persist(); }
                catch (RuntimeException ex) { original.value = previous; error(ex.getMessage()); }
            });
            JButton activateButton = new JButton("Activate preset");
            activateButton.setToolTipText("Saves a recovery snapshot before applying only this preset's settings");
            activateButton.addActionListener(e -> {
                Preset p = (Preset) picker.getSelectedItem();
                if (p == null) return;
                try { activate(p); refreshStatus(); } catch (RuntimeException ex) { error(ex.getMessage()); }
            });
            JButton restoreButton = new JButton("Restore previous settings");
            restoreButton.setToolTipText("Restores values saved before preset activation");
            restoreButton.addActionListener(e -> {
                try { restore(); refreshStatus(); refreshCards(); } catch (RuntimeException ex) { error(ex.getMessage()); }
            });
            JButton delete = new JButton("Delete preset");
            delete.addActionListener(e -> {
                Preset p = (Preset) picker.getSelectedItem();
                if (p == sessionPreset && p != null) { error("Turn off this preset before deleting"); return; }
                if (p != null && JOptionPane.showConfirmDialog(this, "Delete " + p.name + "?",
                    "Confirm", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                    presets.remove(p);
                    try { persist(); refresh(); } catch (RuntimeException ex) { presets.add(p); error(ex.getMessage()); }
                }
            });
            JButton export = new JButton("Export presets");
            export.addActionListener(e -> exportPresets());
            JButton imp = new JButton("Import presets");
            imp.addActionListener(e -> importPresets());
            JButton options = new JButton("Preset options  ▾");
            javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
            for (JButton action : new JButton[] {browse, rename, duplicate, delete}) {
                javax.swing.JMenuItem item = new javax.swing.JMenuItem(action.getText());
                item.addActionListener(e -> action.doClick());
                menu.add(item);
            }
            options.addActionListener(e -> menu.show(options, 0, options.getHeight()));
            options.setEnabled(picker.getSelectedItem() != null);
            picker.addActionListener(e -> options.setEnabled(picker.getSelectedItem() != null));
            browseAction = browse; renameAction = rename; duplicateAction = duplicate; deleteAction = delete;
            status.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 2, 5, 2));
            controls.add(status);
            JButton recoverPluginStates = new JButton("Restore previous plugin states");
            recoverPluginStates.setVisible(pluginRecoveryCorrupt || !pendingPluginRecovery.isEmpty());
            recoverPluginStates.addActionListener(e -> {
                try { recoverPlugins(); recoverPluginStates.setVisible(false); }
                catch (RuntimeException ex) { error(ex.getMessage()); }
                finally { refreshStatus(); refreshCards(); }
            });
            controls.add(recoverPluginStates);
            restoreButton.setVisible(recovery != null || recoveryCorrupt);
            controls.add(restoreButton);
            JButton advanced = new JButton("Advanced  ▾");
            javax.swing.JPopupMenu advancedMenu = new javax.swing.JPopupMenu();
            for (JButton action : new JButton[] {add, capture, removeSetting, edit, export, imp}) {
                javax.swing.JMenuItem item = new javax.swing.JMenuItem(action.getText());
                item.addActionListener(e -> action.doClick());
                advancedMenu.add(item);
            }
            advanced.addActionListener(e -> advancedMenu.show(advanced, 0, advanced.getHeight()));
            controls.add(advanced);
            JPanel encounterControls = new SidebarColumn();
            encounterControls.add(new JLabel("FIND A BOSS OR MONSTER"));
            encounterSearch.setToolTipText("Search encounters");
            encounterSearch.putClientProperty("JTextField.placeholderText", "Search bosses and monsters");
            encounterSearch.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                public void insertUpdate(javax.swing.event.DocumentEvent e) { refreshEncounters(); }
                public void removeUpdate(javax.swing.event.DocumentEvent e) { refreshEncounters(); }
                public void changedUpdate(javax.swing.event.DocumentEvent e) { refreshEncounters(); }
            });
            encounterControls.add(encounterSearch);
            encounterControls.add(encounterResults);
            refreshEncounters();
            encounterPicker.addActionListener(e -> refreshRecommendations());
            encounterControls.add(encounterPicker);
            bossArtwork.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
            encounterControls.add(bossArtwork);
            JButton createFromEncounter = new JButton("Create preset");
            createFromEncounter.addActionListener(e -> {
                RecommendationCatalog.Encounter encounter =
                    (RecommendationCatalog.Encounter) encounterPicker.getSelectedItem();
                if (encounter == null) return;
                if (presets.size() >= MAX_PRESETS) { error("Preset limit reached"); return; }
                String name = JOptionPane.showInputDialog(this, "Preset name", encounter.name);
                if (name == null) return;
                Preset preset = new Preset(name.trim(), encounter.category);
                try {
                    validatePreset(preset);
                    presets.add(preset);
                    persist();
                    refresh();
                    picker.setSelectedItem(preset);
                    JOptionPane.showMessageDialog(this,
                        "Preset created. Add only the settings you want this preset to control. "
                        + "Suggestions are not automatically installed or applied.",
                        "Preset created", JOptionPane.INFORMATION_MESSAGE);
                } catch (RuntimeException ex) {
                    presets.remove(preset);
                    error(ex.getMessage());
                }
            });
            encounterControls.add(createFromEncounter);
            JButton wiki = new JButton("Open OSRS Wiki ↗");
            wiki.setToolTipText("Find gear, requirements and strategies in your browser");
            wiki.addActionListener(e -> {
                RecommendationCatalog.Encounter encounter = (RecommendationCatalog.Encounter) encounterPicker.getSelectedItem();
                if (encounter == null) { error("Select a boss or monster first"); return; }
                String query = java.net.URLEncoder.encode(encounter.name, java.nio.charset.StandardCharsets.UTF_8);
                net.runelite.client.util.LinkBrowser.browse("https://oldschool.runescape.wiki/w/Special:Search?search=" + query);
            });
            encounterControls.add(wiki);
            encounterControls.add(new JLabel("Recommended plugins"));
            encounterControls.add(recommendationRows);
            JButton resetDismissals = new JButton("Show dismissed suggestions");
            resetDismissals.addActionListener(e -> {
                dismissedRecommendations.clear();
                config.unsetConfiguration(GROUP, DISMISSED);
                refreshRecommendations();
            });
            encounterControls.add(resetDismissals);
            javax.swing.JTabbedPane tabs = new javax.swing.JTabbedPane();
            tabs.addTab("My Presets", SidebarColumn.scroll(controls));
            tabs.addTab("Boss Library", SidebarColumn.scroll(encounterControls));
            tabs.setFocusable(false);
            add(tabs, BorderLayout.CENTER);
            SidebarStyle.apply(this);
            refreshRecommendations();
            refresh();
        }
        private void refresh() {
            Preset selected = (Preset) picker.getSelectedItem();
            picker.removeAllItems();
            String query = presetSearch.getText().trim().toLowerCase(java.util.Locale.ROOT);
            for (Preset p : presets) {
                if (p.name.toLowerCase(java.util.Locale.ROOT).contains(query)
                    || p.tag.toLowerCase(java.util.Locale.ROOT).contains(query)) picker.addItem(p);
            }
            if (selected != null) {
                for (int i = 0; i < picker.getItemCount(); i++) {
                    if (picker.getItemAt(i) == selected) {
                        picker.setSelectedIndex(i);
                        break;
                    }
                }
            }
            refreshStatus();
            refreshCards();
        }
        private void refreshCards() {
            cards.removeAll();
            for (int i = 0; i < picker.getItemCount(); i++) {
                Preset p = picker.getItemAt(i);
                JPanel card = new SidebarColumn();
                card.setBackground(SidebarStyle.SURFACE);
                card.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createLineBorder(SidebarStyle.BORDER),
                    javax.swing.BorderFactory.createEmptyBorder(7, 7, 7, 7)));
                JButton header = new JButton("<html><body style='width:85px'>" + p.name.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + (expanded == p ? " ▴" : " ▾") + "</body></html>");
                header.setToolTipText(p.name);
                header.setFont(net.runelite.client.ui.FontManager.getRunescapeBoldFont());
                header.setForeground(SidebarStyle.GOLD);
                header.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
                header.addActionListener(e -> {
                    picker.setSelectedItem(p);
                    expanded = expanded == p ? null : p;
                    refreshCards();
                });
                JPanel top = new JPanel(new BorderLayout(4, 0));
                top.setOpaque(false);
                header.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 2, 4, 2));
                header.setContentAreaFilled(false);
                JLabel artwork = new JLabel();
                String encounterName = p.name.toLowerCase(java.util.Locale.ROOT);
                int iconId = encounterName.contains("vorkath") ? 21907 :
                    encounterName.contains("theatre") || encounterName.contains("theater") ? 22325 :
                    encounterName.contains("xeric") ? 20997 :
                    encounterName.contains("amascut") ? 27275 :
                    encounterName.contains("zulrah") ? 12926 :
                    encounterName.contains("inferno") ? 21295 : 4151;
                net.runelite.client.util.AsyncBufferedImage image = itemManager.getImage(iconId);
                if (image != null) image.addTo(artwork);
                top.add(artwork, BorderLayout.WEST);
                top.add(header, BorderLayout.CENTER);
                javax.swing.JToggleButton toggle = new javax.swing.JToggleButton("", sessionPreset == p) {
                    @Override protected void paintComponent(java.awt.Graphics graphics) {
                        java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
                        try {
                            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                            int x = (getWidth() - 32) / 2, y = (getHeight() - 16) / 2;
                            g.setColor(isSelected() ? SidebarStyle.ACCENT : SidebarStyle.BORDER);
                            g.fillRoundRect(x, y, 32, 16, 16, 16);
                            g.setColor(isEnabled() ? SidebarStyle.TEXT : SidebarStyle.MUTED);
                            g.fillOval(x + (isSelected() ? 18 : 2), y + 2, 12, 12);
                        } finally { g.dispose(); }
                    }
                };
                toggle.setPreferredSize(new java.awt.Dimension(36, 24));
                toggle.setBorderPainted(false);
                toggle.setContentAreaFilled(false);
                toggle.getAccessibleContext().setAccessibleName("Activate " + p.name);
                toggle.setFocusPainted(false);
                toggle.setMargin(new java.awt.Insets(3, 6, 3, 6));
                toggle.setToolTipText(sessionPreset == p ? "Turn off and restore previous states" : "Enable selected plugins for this session");
                toggle.setFont(net.runelite.client.ui.FontManager.getRunescapeBoldFont());
                toggle.setForeground(sessionPreset == p ? new java.awt.Color(113,190,150) : SidebarStyle.MUTED);
                toggle.setEnabled(sessionPreset == p || (sessionPreset == null && p.pluginClasses != null && !p.pluginClasses.isEmpty()));
                toggle.addActionListener(e -> { try { togglePlugins(p); } catch (RuntimeException ex) { error(ex.getMessage()); } finally { refreshStatus(); refreshCards(); } });
                top.add(toggle, BorderLayout.EAST);
                card.add(top);
                JLabel detail = new JLabel(p.tag + " · " + (p.pluginClasses == null ? 0 : p.pluginClasses.size()) + (p.pluginClasses != null && p.pluginClasses.size() == 1 ? " plugin" : " plugins"));
                detail.setForeground(SidebarStyle.MUTED);
                detail.setFont(net.runelite.client.ui.FontManager.getRunescapeFont());
                detail.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 2, 3, 2));
                card.add(detail);
                if (expanded == p && sessionPreset != p) {
                    JButton manage = new JButton("Add / edit plugins");
                    manage.addActionListener(e -> { picker.setSelectedItem(p); browseAction.doClick(); });
                    card.add(manage);
                    JButton more = new JButton("More options ▾");
                    more.addActionListener(e -> {
                        picker.setSelectedItem(p);
                        javax.swing.JPopupMenu popup = new javax.swing.JPopupMenu();
                        for (JButton action : new JButton[]{renameAction, duplicateAction, deleteAction}) {
                            javax.swing.JMenuItem item = new javax.swing.JMenuItem(action.getText());
                            item.addActionListener(event -> action.doClick());
                            popup.add(item);
                        }
                        popup.show(more, 0, more.getHeight());
                    });
                    card.add(more);
                    JButton apply = new JButton("Apply saved settings");
                    apply.setEnabled(!p.settings.isEmpty() && recovery == null);
                    apply.addActionListener(e -> {
                        try { activate(p); refreshStatus(); refreshCards(); }
                        catch (RuntimeException ex) { error(ex.getMessage()); }
                    });
                    if (!p.settings.isEmpty()) card.add(apply);
                }
                cards.add(card);
                cards.add(javax.swing.Box.createVerticalStrut(6));
            }
            if (picker.getItemCount() == 0) cards.add(new JLabel("Create a preset to get started"));
            cards.revalidate();
            cards.repaint();
        }
        private final JPanel encounterResults = new SidebarColumn();

        private void refreshEncounters() {
            RecommendationCatalog.Encounter selected = (RecommendationCatalog.Encounter) encounterPicker.getSelectedItem();
            String query = encounterSearch.getText().trim().toLowerCase(java.util.Locale.ROOT);
            java.util.List<RecommendationCatalog.Encounter> matches = new ArrayList<>();
            for (RecommendationCatalog.Encounter e : RecommendationCatalog.encounters()) {
                String name = e.name.toLowerCase(java.util.Locale.ROOT);
                String alias = e.id.equals("theatre-of-blood") ? "tob" : e.id.equals("chambers-of-xeric") ? "cox" : e.id.equals("tombs-of-amascut") ? "toa" : e.id.equals("king-black-dragon") ? "kbd" : "";
                if (name.contains(query) || e.category.toLowerCase(java.util.Locale.ROOT).contains(query) || (!alias.isEmpty() && alias.startsWith(query))) matches.add(e);
            }
            matches.sort(java.util.Comparator.comparing((RecommendationCatalog.Encounter e) -> !e.name.toLowerCase(java.util.Locale.ROOT).startsWith(query)).thenComparing(e -> e.name, String.CASE_INSENSITIVE_ORDER));
            encounterPicker.setModel(new javax.swing.DefaultComboBoxModel<>(matches.toArray(new RecommendationCatalog.Encounter[0])));
            if (selected != null) for (RecommendationCatalog.Encounter e : matches) if (e.id.equals(selected.id)) { encounterPicker.setSelectedItem(e); break; }
            encounterResults.removeAll();
            if (!query.isEmpty()) {
                JLabel count = new JLabel(matches.isEmpty() ? "No matches — try another name" : matches.size() + " matching encounters");
                count.setForeground(SidebarStyle.MUTED);
                encounterResults.add(count);
                for (RecommendationCatalog.Encounter e : matches.subList(0, Math.min(8, matches.size()))) {
                    JButton result = new JButton("<html><b>" + e.name.replace("&", "&amp;").replace("<", "&lt;") + "</b><br>" + e.category + "</html>");
                    JLabel spriteLabel = new JLabel();
                    net.runelite.client.util.AsyncBufferedImage sprite = itemManager.getImage(encounterIcon(e.id));
                    if (sprite != null) sprite.addTo(spriteLabel);
                    JPanel resultRow = new JPanel(new BorderLayout(5, 0));
                    resultRow.setBackground(SidebarStyle.SURFACE);
                    resultRow.add(spriteLabel, BorderLayout.WEST);
                    result.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
                    result.setFont(net.runelite.client.ui.FontManager.getRunescapeFont());
                    result.setForeground(SidebarStyle.GOLD);
                    result.setBackground(SidebarStyle.SURFACE);
                    result.setBorder(javax.swing.BorderFactory.createCompoundBorder(javax.swing.BorderFactory.createLineBorder(SidebarStyle.BORDER), javax.swing.BorderFactory.createEmptyBorder(6,8,6,8)));
                    result.addActionListener(event -> { encounterPicker.setSelectedItem(e); encounterResults.setVisible(false); refreshRecommendations(); });
                    resultRow.add(result, BorderLayout.CENTER);
                    encounterResults.add(resultRow);
                    encounterResults.add(javax.swing.Box.createVerticalStrut(3));
                }
                if (matches.size() > 8) encounterResults.add(new JLabel("Refine search or use the list below"));
            }
            encounterResults.setVisible(!query.isEmpty());
            encounterResults.revalidate();
            encounterResults.repaint();
            refreshRecommendations();
        }
        private int encounterIcon(String id) {
        return switch (id) {
                    case "vorkath" -> 21907; // Vorkath's head
                    case "theatre-of-blood" -> 22325; // Scythe of vitur
                    case "chambers-of-xeric" -> 20997; // Twisted bow
                    case "tombs-of-amascut" -> 27275; // Tumeken's shadow
                    case "zulrah" -> 12926; // Toxic blowpipe
                    case "gauntlet" -> 25865; // Bow of faerdhinen
                    case "inferno" -> 21295; // Infernal cape
                    case "nightmare" -> 24417; // Inquisitor's mace
                    default -> 4151; // Abyssal whip, generic PvM
        };
        }
        private void refreshRecommendations() {
            recommendationRows.removeAll();
            bossArtwork.setIcon(null);
            RecommendationCatalog.Encounter encounter =
                (RecommendationCatalog.Encounter) encounterPicker.getSelectedItem();
            if (encounter != null) {
                int item = encounterIcon(encounter.id);
                net.runelite.client.util.AsyncBufferedImage sprite = itemManager.getImage(item);
                if (sprite != null) sprite.addTo(bossArtwork);
                for (RecommendationCatalog.Recommendation recommendation :
                    RecommendationCatalog.visible(encounter, dismissedRecommendations)) {
                    JPanel row = new JPanel(new BorderLayout(3, 3));
                    row.setBackground(SidebarStyle.SURFACE);
                    row.setBorder(javax.swing.BorderFactory.createCompoundBorder(javax.swing.BorderFactory.createLineBorder(SidebarStyle.BORDER), javax.swing.BorderFactory.createEmptyBorder(6,6,6,6)));
                    JLabel description = new JLabel("<html><b>" + recommendation.name
                        + "</b><br>" + recommendation.description + "</html>");
                    description.setText("<html><body style='width:145px'><b>" + recommendation.name + "</b><br>" + recommendation.description + "</body></html>");
                    row.add(description, BorderLayout.CENTER);
                    boolean available = false;
                    for (Plugin candidate : pluginManager.getPlugins()) {
                        PluginDescriptor descriptor = candidate.getClass().getAnnotation(PluginDescriptor.class);
                        if (descriptor != null && descriptor.name().equalsIgnoreCase(recommendation.name)) {
                            available = true;
                            break;
                        }
                    }
                    JLabel detection = new JLabel(available ? "Loaded in client" : "Not detected");
                    detection.setForeground(available ? new java.awt.Color(113, 190, 150)
                        : new java.awt.Color(209, 171, 108));
                    row.add(detection, BorderLayout.NORTH);
                    JButton dismiss = new JButton("Not for me");
                    dismiss.setToolTipText("Hide this suggestion for this encounter");
                    dismiss.addActionListener(e -> {
                        dismissedRecommendations.add(RecommendationCatalog.key(
                            encounter.id, recommendation.id));
                        config.setConfiguration(GROUP, DISMISSED,
                            RecommendationCatalog.serializeDismissals(dismissedRecommendations));
                        refreshRecommendations();
                    });
                    JPanel actions = new JPanel(new BorderLayout(3,0));
                    actions.setOpaque(false);
                    actions.add(dismiss, BorderLayout.EAST);
                    row.add(actions, BorderLayout.SOUTH);
                    recommendationRows.add(row);
                    recommendationRows.add(javax.swing.Box.createVerticalStrut(5));
                }
            }
            if (recommendationRows.getComponentCount() == 0)
                recommendationRows.add(new JLabel("No curated suggestions yet"));
            recommendationRows.revalidate();
            recommendationRows.repaint();
        }
        private void refreshStatus() {
            status.setText(pluginRecoveryCorrupt ? "Plugin recovery damaged" : sessionPreset == null && !pendingPluginRecovery.isEmpty() ? "Previous plugin states need restoration" : sessionPreset != null ? "Active: " + sessionPreset.name : presetsCorrupt ? "Saved presets damaged - edits blocked" : recoveryCorrupt ? "Recovery damaged - activation blocked" : recovery == null ? "No preset active" : "Active: " + active);
        }
        private void error(String message) {
            JOptionPane.showMessageDialog(this, message, "Preset Manager", JOptionPane.ERROR_MESSAGE);
        }
    }
}
