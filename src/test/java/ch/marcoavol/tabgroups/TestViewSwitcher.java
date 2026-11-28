package ch.marcoavol.tabgroups;

import ch.marcoavol.tabgroups.view.ViewSwitcher;
import com.intellij.ide.ui.UISettings;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import javax.swing.SwingConstants;

/**
 * Switching between the tab bar and the tool window. The tool window manager of light tests has no tool windows, so
 * this covers the tab placement; where the tool window goes is covered by {@link TestViewPosition}.
 */
public class TestViewSwitcher extends BasePlatformTestCase {

    private int originalPlacement;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        originalPlacement = UISettings.getInstance().getEditorTabPlacement();
    }

    @Override
    protected void tearDown() throws Exception {
        try {
            UISettings.getInstance().setEditorTabPlacement(originalPlacement);
            UISettings.getInstance().fireUISettingsChanged();
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    public void testUseTabGroupsHidesTheTabBar() {
        UISettings.getInstance().setEditorTabPlacement(SwingConstants.LEFT);
        assertFalse(ViewSwitcher.isTabBarHidden());
        ViewSwitcher.useTabGroups(getProject());
        assertTrue(ViewSwitcher.isTabBarHidden());
        assertEquals(UISettings.TABS_NONE, UISettings.getInstance().getEditorTabPlacement());
    }

    public void testUseTabBarShowsTheTabBarAgain() {
        ViewSwitcher.useTabGroups(getProject());
        ViewSwitcher.useTabBar(getProject());
        assertFalse(ViewSwitcher.isTabBarHidden());
    }
}
