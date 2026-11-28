package com.presetmanager;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import net.runelite.client.ui.FontManager;

/** Compact RuneLite-style visual treatment, using RuneLite-provided game typography. */
final class SidebarStyle {
    static final Color BACKGROUND = new Color(32, 34, 37);
    static final Color SURFACE = new Color(43, 46, 50);
    static final Color BORDER = new Color(65, 69, 74);
    static final Color TEXT = new Color(225, 227, 229);
    static final Color MUTED = new Color(160, 167, 174);
    static final Color ACCENT = new Color(113, 190, 150);
    static final Color GOLD = new Color(224, 170, 74);

    static void apply(JComponent root) {
        style(root);
    }

    private static void style(Component component) {
        if (component instanceof JComponent) {
            JComponent c = (JComponent) component;
            if (c.getBackground() instanceof javax.swing.plaf.UIResource) c.setBackground(BACKGROUND);
            if (c.getForeground() instanceof javax.swing.plaf.UIResource) c.setForeground(TEXT);
            if (c instanceof JLabel || c instanceof AbstractButton || c instanceof JTextField
                || c instanceof javax.swing.JComboBox || c instanceof JTabbedPane) {
                if (c.getFont() instanceof javax.swing.plaf.UIResource) c.setFont(FontManager.getRunescapeFont());
            }
            if (component instanceof JPanel) {
                if (c.getBorder() == null || c.getBorder() instanceof javax.swing.plaf.UIResource) c.setBorder(BorderFactory.createEmptyBorder(4, 5, 4, 5));
            } else if (component instanceof JTextField) {
                if (c.getBackground() instanceof javax.swing.plaf.UIResource || BACKGROUND.equals(c.getBackground())) c.setBackground(SURFACE);
                if (c.getBorder() == null || c.getBorder() instanceof javax.swing.plaf.UIResource) c.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER),
                    BorderFactory.createEmptyBorder(5, 7, 5, 7)));
            } else if (component instanceof AbstractButton) {
                c.setBackground(SURFACE);
                c.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER),
                    BorderFactory.createEmptyBorder(6, 7, 6, 7)));
                ((AbstractButton) c).setFocusPainted(false);
            } else if (component instanceof JLabel) {
                c.setOpaque(false);
                if (TEXT.equals(c.getForeground())) c.setForeground(MUTED);
                String label = ((JLabel) c).getText();
                if (label != null && (label.equals("SELECTIVE PRESETS") || label.equals("ENCOUNTER RECOMMENDATIONS"))) {
                    c.setFont(FontManager.getRunescapeBoldFont());
                    c.setForeground(GOLD);
                }
            }
        }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) style(child);
        }
    }

    private SidebarStyle() {}
}
