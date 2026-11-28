package ch.marcoavol.tabgroups.settings;

/** The available grouping criteria; combinable like the "Group By" options in the Changes view. */
public enum GroupingRule {
    MODULE,
    PACKAGE,
    /**
     * Not a criterion of its own but an option of {@link #PACKAGE}, like "Flatten View" in the TODO view: packages and
     * directories are shown as one flat level (e.g. {@code com.example.ui}) instead of nested.
     */
    FLATTEN
}
