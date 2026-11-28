package ch.marcoavol.tabgroups.view;

import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.wm.ToolWindowAnchor;
import org.jetbrains.annotations.NotNull;

import javax.swing.SwingConstants;

/**
 * Maps between the editor tab placement ({@link UISettings#getEditorTabPlacement()}) and the anchor of
 * the Tab Groups tool window, so that switching views keeps the current position.
 */
public final class ViewPosition {

    private ViewPosition() {
    }

    /**
     * Where the tool window goes when switching away from the tab bar. Tool windows cannot be docked at the
     * top in the new UI, and a tree reads better vertically, so a tab bar at the top maps to the right.
     */
    public static @NotNull ToolWindowAnchor anchorForTabPlacement(int placement) {
        return switch (placement) {
            case SwingConstants.LEFT -> ToolWindowAnchor.LEFT;
            case SwingConstants.BOTTOM -> ToolWindowAnchor.BOTTOM;
            default -> ToolWindowAnchor.RIGHT; // RIGHT, TOP, or NONE
        };
    }

    /** Where the tab bar goes when switching away from the tool window. */
    public static int tabPlacementForAnchor(@NotNull ToolWindowAnchor anchor) {
        if (anchor == ToolWindowAnchor.LEFT) return SwingConstants.LEFT;
        if (anchor == ToolWindowAnchor.RIGHT) return SwingConstants.RIGHT;
        if (anchor == ToolWindowAnchor.BOTTOM) return SwingConstants.BOTTOM;
        return SwingConstants.TOP;
    }
}
