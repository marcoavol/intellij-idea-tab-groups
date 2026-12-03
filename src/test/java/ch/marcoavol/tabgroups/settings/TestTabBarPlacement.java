package ch.marcoavol.tabgroups.settings;

import com.intellij.ide.ui.UISettings;
import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.wm.ToolWindowAnchor;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import javax.swing.SwingConstants;

/**
 * <i>Hide default tab bar</i>: the tab bar is hidden once on the first start, and shown again on the side of the
 * tool window.
 */
public class TestTabBarPlacement extends BasePlatformTestCase {

    private static final String HIDDEN_ON_FIRST_START = "ch.marcoavol.tabgroups.tabBarHiddenOnFirstStart";

    private int originalPlacement;
    private boolean originalHiddenOnFirstStart;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        originalPlacement = UISettings.getInstance().getEditorTabPlacement();
        originalHiddenOnFirstStart = PropertiesComponent.getInstance().isTrueValue(HIDDEN_ON_FIRST_START);
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            UISettings.getInstance().setEditorTabPlacement(originalPlacement);
            UISettings.getInstance().fireUISettingsChanged();
            PropertiesComponent.getInstance().setValue(HIDDEN_ON_FIRST_START, originalHiddenOnFirstStart);
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    public void testTabBarIsHiddenOnlyOnTheFirstStart() {
        PropertiesComponent.getInstance().setValue(HIDDEN_ON_FIRST_START, false);
        UISettings.getInstance().setEditorTabPlacement(SwingConstants.TOP);

        TabBarPlacement.hideOnFirstStart();
        assertTrue(TabBarPlacement.isHidden());

        // Shown again by the user, it stays shown at the next start.
        UISettings.getInstance().setEditorTabPlacement(SwingConstants.TOP);
        TabBarPlacement.hideOnFirstStart();
        assertFalse(TabBarPlacement.isHidden());
    }

    public void testShownTabBarGoesToTheSideOfTheToolWindow() {
        assertEquals(SwingConstants.LEFT, TabBarPlacement.sideOf(ToolWindowAnchor.LEFT));
        assertEquals(SwingConstants.RIGHT, TabBarPlacement.sideOf(ToolWindowAnchor.RIGHT));
        assertEquals(SwingConstants.BOTTOM, TabBarPlacement.sideOf(ToolWindowAnchor.BOTTOM));
        assertEquals(SwingConstants.TOP, TabBarPlacement.sideOf(ToolWindowAnchor.TOP));
        assertEquals(SwingConstants.TOP, TabBarPlacement.sideOf(null));
    }

    public void testHidingAndShowingSetsTheTabPlacement() {
        TabBarPlacement.setHidden(true);
        assertEquals(UISettings.TABS_NONE, UISettings.getInstance().getEditorTabPlacement());
        // Light tests have no project window with the tool window, so the tab bar comes back at the top.
        TabBarPlacement.setHidden(false);
        assertEquals(SwingConstants.TOP, UISettings.getInstance().getEditorTabPlacement());
    }
}
