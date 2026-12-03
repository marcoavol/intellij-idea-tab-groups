package ch.marcoavol.tabgroups.changelist;

import ch.marcoavol.tabgroups.TabGroupsBundle;
import com.intellij.ide.ui.laf.darcula.ui.DarculaButtonUI;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.vcs.changes.LocalChangeList;
import com.intellij.ui.ClientProperty;
import com.intellij.ui.CollectionComboBoxModel;
import com.intellij.ui.SimpleListCellRenderer;
import org.jetbrains.annotations.NotNull;

import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComponent;
import java.util.List;

/**
 * Asks to which changelist the open tabs go, like <i>Move to Another Changelist</i>, and whether they replace its
 * saved tabs or are added to them. The buttons are <i>Cancel</i>, <i>Add</i> and <i>Replace</i> from left to right,
 * on every OS; both choices are styled as default buttons, and <i>Replace</i>, the rightmost, is the one Enter presses.
 */
public final class MoveTabsDialog extends DialogWrapper {

    private static final int ADD_EXIT_CODE = NEXT_USER_EXIT_CODE;

    private final ComboBox<LocalChangeList> target;
    private final Action add;

    /** {@code targets} must not be empty; the first one is preselected. */
    public MoveTabsDialog(@NotNull Project project, @NotNull List<LocalChangeList> targets) {
        super(project);
        target = new ComboBox<>(new CollectionComboBoxModel<>(targets, targets.get(0)));
        target.setRenderer(SimpleListCellRenderer.create("", LocalChangeList::getName));
        setTitle(TabGroupsBundle.message("dialog.moveTabs.title"));
        setOKButtonText(TabGroupsBundle.message("dialog.moveTabs.replace"));
        add = new DialogWrapperExitAction(TabGroupsBundle.message("dialog.moveTabs.add"), ADD_EXIT_CODE);
        init();
    }

    @Override
    protected @NotNull JComponent createCenterPanel() {
        return target;
    }

    @Override
    public @NotNull JComponent getPreferredFocusedComponent() {
        return target;
    }

    @Override
    protected Action @NotNull [] createActions() {
        return new Action[]{getCancelAction(), add, getOKAction()};
    }

    /** Styles <i>Add</i> like the default button, which only <i>Replace</i> can be. */
    @Override
    protected JButton createJButtonForAction(Action action) {
        JButton button = super.createJButtonForAction(action);
        if (action == add) ClientProperty.put(button, DarculaButtonUI.DEFAULT_STYLE_KEY, true);
        return button;
    }

    /** Shows the dialog; true unless it was cancelled. */
    public boolean showAndChoose() {
        show();
        return isOK() || getExitCode() == ADD_EXIT_CODE;
    }

    public @NotNull LocalChangeList getTarget() {
        return target.getItem();
    }

    public boolean isReplace() {
        return isOK();
    }
}
