package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.ide.ui.UISettings;
import com.intellij.openapi.util.CheckedDisposable;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentManager;
import kotlin.Unit;

import javax.swing.SwingConstants;

/**
 * The tool window is independent of the tab bar: it is available from the start and its tree is created the first
 * time it is shown, whatever the tab placement. Light tests have no tool windows from plugin.xml, so the tool window
 * is registered here.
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

    /** As when the IDE shows the tool window for the first time: it creates the content, which is the tree. */
    private TabGroupsPanel open() {
        new TabGroupsToolWindowFactory().createToolWindowContent(getProject(), toolWindow);
        ContentManager contentManager = toolWindow.getContentManager();
        assertEquals(1, contentManager.getContentCount());
        Content content = contentManager.getContent(0);
        assertNotNull(content);
        assertInstanceOf(content.getComponent(), TabGroupsPanel.class);
        return (TabGroupsPanel) content.getComponent();
    }

    /**
     * Tells whether the panel gets disposed (Disposer.isDisposed is deprecated); registering it fails if the panel
     * already is.
     */
    private static CheckedDisposable disposalOf(TabGroupsPanel panel) {
        CheckedDisposable disposal = Disposer.newCheckedDisposable();
        Disposer.register(panel, disposal);
        return disposal;
    }

    public void testIsAvailableWhateverTheTabPlacement() {
        TabGroupsToolWindowFactory factory = new TabGroupsToolWindowFactory();
        UISettings.getInstance().setEditorTabPlacement(SwingConstants.TOP);
        assertTrue(factory.shouldBeAvailable(getProject()));
        UISettings.getInstance().setEditorTabPlacement(UISettings.TABS_NONE);
        assertTrue(factory.shouldBeAvailable(getProject()));
    }

    public void testShowingCreatesTheTree() {
        assertFalse(disposalOf(open()).isDisposed());
    }

    /** Showing or hiding the tab bar leaves the tree as it is. */
    public void testChangingTheTabPlacementKeepsTheTree() {
        TabGroupsPanel panel = open();
        UISettings.getInstance().setEditorTabPlacement(UISettings.TABS_NONE);
        UISettings.getInstance().fireUISettingsChanged();
        UISettings.getInstance().setEditorTabPlacement(SwingConstants.TOP);
        UISettings.getInstance().fireUISettingsChanged();
        assertEquals(1, toolWindow.getContentManager().getContentCount());
        assertFalse(disposalOf(panel).isDisposed());
    }
}
