package ch.marcoavol.tabgroups.tree;

import org.jetbrains.annotations.NotNull;

/**
 * Top-level nodes of the Project view that show files outside the project's modules. Their tabs get groups of their
 * own, which never merge with a module or package of the project.
 */
public enum Area {
    /** Files of libraries and SDKs. */
    EXTERNAL_LIBRARIES("External Libraries"),
    /** Scratch files, consoles and IDE extensions. */
    SCRATCHES_AND_CONSOLES("Scratches and Consoles");

    private final String label;

    Area(@NotNull String label) {
        this.label = label;
    }

    /** The name the Project view shows; also part of the pin keys, so it must not change. */
    public @NotNull String label() {
        return label;
    }
}
