package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.view.ViewPosition;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.wm.ToolWindowAnchor;
import junit.framework.TestCase;

import javax.swing.SwingConstants;

public class TestViewPosition extends TestCase {

    public void testTabPlacementToAnchor() {
        assertEquals(ToolWindowAnchor.LEFT, ViewPosition.anchorForTabPlacement(SwingConstants.LEFT));
        assertEquals(ToolWindowAnchor.RIGHT, ViewPosition.anchorForTabPlacement(SwingConstants.RIGHT));
        assertEquals(ToolWindowAnchor.BOTTOM, ViewPosition.anchorForTabPlacement(SwingConstants.BOTTOM));
        // Tool windows cannot be docked at the top: a tab bar at the top maps to the right.
        assertEquals(ToolWindowAnchor.RIGHT, ViewPosition.anchorForTabPlacement(SwingConstants.TOP));
        assertEquals(ToolWindowAnchor.RIGHT, ViewPosition.anchorForTabPlacement(UISettings.TABS_NONE));
    }

    public void testAnchorToTabPlacement() {
        assertEquals(SwingConstants.LEFT, ViewPosition.tabPlacementForAnchor(ToolWindowAnchor.LEFT));
        assertEquals(SwingConstants.RIGHT, ViewPosition.tabPlacementForAnchor(ToolWindowAnchor.RIGHT));
        assertEquals(SwingConstants.BOTTOM, ViewPosition.tabPlacementForAnchor(ToolWindowAnchor.BOTTOM));
        assertEquals(SwingConstants.TOP, ViewPosition.tabPlacementForAnchor(ToolWindowAnchor.TOP));
    }
}
