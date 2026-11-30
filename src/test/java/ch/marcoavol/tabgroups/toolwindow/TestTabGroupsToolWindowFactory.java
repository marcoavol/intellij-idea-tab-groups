package ch.marcoavol.tabgroups.toolwindow;

import ch.marcoavol.tabgroups.view.TabPlacementListener;
import ch.marcoavol.tabgroups.view.ViewSwitcher;
import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentManager;
import kotlin.Unit;

import javax.swing.SwingConstants;

/**
 * The tree exists only while the tool window is used: it is created on project open with the tool window active,
 * disposed with all its listeners by "Use Tab Bar" and created again by "Use Tab Groups". Light tests have no tool
 * windows from plugin.xml, so the tool window is registered here.
 */
public class TestTabGroupsToolWindowFactory extends BasePlatformTestCase {

    private int originalPlacement;
    private ToolWindow toolWindow;

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        originalPlacement = UISettings.getInstance().getEditorTabPlacement();
        toolWindow = ToolWindowManager.getInstance(getProject())
                .registerToolWindow(TabGroupsToolWindowFactory.ID, builder -> Unit.INSTANCE);
    }

    // unregisterToolWindow is deprecated in favour of ToolWindow.remove(), which does nothing for the tool windows of
    // light tests (ToolWindowHeadlessManagerImpl); only unregisterToolWindow disposes the tool window's content.
    @SuppressWarnings("deprecation")
    @Override
    protected void tearDown() throws Exception {
        try {
            ToolWindowManager.getInstance(getProject()).unregisterToolWindow(TabGroupsToolWindowFactory.ID);
            UISettings.getInstance().setEditorTabPlacement(originalPlacement);
            UISettings.getInstance().fireUISettingsChanged();
        } catch (Throwable e) {
            addSuppressedException(e);
        } finally {
            super.tearDown();
        }
    }

    /** As on project open with the tab bar hidden: the IDE creates the content, which is the tree. */
    private TabGroupsPanel openWithTabGroups() {
        UISettings.getInstance().setEditorTabPlacement(UISettings.TABS_NONE);
        new TabGroupsToolWindowFactory().createToolWindowContent(getProject(), toolWindow);
        return panel();
    }

    private TabGroupsPanel panel() {
        ContentManager contentManager = toolWindow.getContentManager();
        assertEquals(1, contentManager.getContentCount());
        Content content = contentManager.getContent(0);
        assertNotNull(content);
        assertInstanceOf(content.getComponent(), TabGroupsPanel.class);
        return (TabGroupsPanel) content.getComponent();
    }

    public void testOpeningWithTabGroupsCreatesTheTree() {
        TabGroupsPanel panel = openWithTabGroups();
        assertFalse(Disposer.isDisposed(panel));
    }

    public void testAddingTheTreeTwiceKeepsOne() {
        TabGroupsPanel panel = openWithTabGroups();
        TabGroupsToolWindowFactory.addPanel(getProject(), toolWindow);
        assertSame(panel, panel());
    }

    public void testUseTabBarDisposesTheTree() {
        TabGroupsPanel panel = openWithTabGroups();
        ViewSwitcher.useTabBar(getProject());
        assertEquals(0, toolWindow.getContentManager().getContentCount());
        assertTrue(Disposer.isDisposed(panel));
    }

    public void testUseTabGroupsCreatesTheTreeAgain() {
        TabGroupsPanel disposed = openWithTabGroups();
        ViewSwitcher.useTabBar(getProject());
        ViewSwitcher.useTabGroups(getProject());
        TabGroupsPanel panel = panel();
        assertNotSame(disposed, panel);
        assertFalse(Disposer.isDisposed(panel));
    }

    /**
     * Showing the tab bar in Configure Editor Tabs disposes the tree, like "Use Tab Bar". The tool window of light
     * tests is never available, so this checks the tree.
     */
    public void testShowingTheTabBarInTheSettingsDisposesTheTree() {
        TabGroupsPanel panel = openWithTabGroups();
        UISettings.getInstance().setEditorTabPlacement(SwingConstants.TOP);
        new TabPlacementListener().uiSettingsChanged(UISettings.getInstance());
        assertEquals(0, toolWindow.getContentManager().getContentCount());
        assertTrue(Disposer.isDisposed(panel));
        assertEquals(SwingConstants.TOP, UISettings.getInstance().getEditorTabPlacement());
    }

    /** With the tab bar hidden, settings changes keep the tree. */
    public void testOtherSettingsChangesKeepTheTree() {
        TabGroupsPanel panel = openWithTabGroups();
        new TabPlacementListener().uiSettingsChanged(UISettings.getInstance());
        assertSame(panel, panel());
        assertFalse(Disposer.isDisposed(panel));
    }
}
