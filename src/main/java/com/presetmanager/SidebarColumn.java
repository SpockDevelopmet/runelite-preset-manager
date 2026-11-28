package com.presetmanager;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.ScrollPaneConstants;

/** Width-tracking, content-height sidebar rather than equal-height grid cells. */
final class SidebarColumn extends JPanel implements Scrollable {
    SidebarColumn() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
    }

    @Override protected void addImpl(Component component, Object constraints, int index) {
        if (component instanceof javax.swing.JComponent) {
            javax.swing.JComponent child = (javax.swing.JComponent) component;
            child.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        super.addImpl(component, constraints, index);
    }

    @Override public void doLayout() {
        for (Component child : getComponents()) {
            Dimension preferred = child.getPreferredSize();
            child.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferred.height));
        }
        super.doLayout();
    }

    @Override public Dimension getPreferredScrollableViewportSize() {
        return new Dimension(210, 400);
    }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
    @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(16, visible.height - 16);
    }

    static JScrollPane scroll(JPanel panel) {
        JScrollPane pane = new JScrollPane(panel, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        pane.setBorder(null);
        pane.getVerticalScrollBar().setUnitIncrement(16);
        return pane;
    }
}
