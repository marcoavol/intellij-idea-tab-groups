package ch.marcoavol.tabgroups.toolwindow;

import com.intellij.openapi.editor.colors.CodeInsightColors;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.openapi.editor.colors.EditorColorsScheme;
import com.intellij.openapi.editor.markup.TextAttributes;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vcs.FileStatusManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.problems.WolfTheProblemSolver;
import com.intellij.ui.SimpleTextAttributes;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;

/**
 * How a tab's name looks, as in the tab bar (see the platform's {@code EditorsSplitters.applyTabColor}): the name
 * colour (see {@link FileColors#foregroundColor}), a red wavy underline for files with errors, and italics for the
 * preview tab.
 */
final class TabTextStyle {

    private TabTextStyle() {
    }

    /** @param knownColor the name colour from {@link FileColors}, {@code null} while it is not computed yet */
    static SimpleTextAttributes of(@NotNull Project project, @NotNull VirtualFile file, boolean preview,
                                   @Nullable Color knownColor) {
        EditorColorsScheme scheme = EditorColorsManager.getInstance().getSchemeForCurrentUITheme();
        Color color = knownColor;
        if (color == null) color = FileStatusManager.getInstance(project).getStatus(file).getColor(); // not computed yet
        int style = preview ? SimpleTextAttributes.STYLE_ITALIC : SimpleTextAttributes.STYLE_PLAIN;
        Color waveColor = null;
        if (WolfTheProblemSolver.getInstance(project).isProblemFile(file)) {
            TextAttributes errors = scheme.getAttributes(CodeInsightColors.ERRORS_ATTRIBUTES);
            waveColor = errors != null ? errors.getEffectColor() : null;
            if (waveColor != null) style |= SimpleTextAttributes.STYLE_WAVED;
        }
        return new SimpleTextAttributes(null, color, waveColor, style);
    }
}
