# Tab Groups – IntelliJ IDEA plugin

Groups open editor tabs by **module** and **package/directory**, like the *Group By*
options in the TODO and Commit/Changes tool windows. Language-agnostic.

## Usage
- Editor tabs' **⋮** menu → **Tab-Gruppen verwenden**: hides the tab bar (*Tab placement: None*) and shows
  the **Tab-Gruppen** tool window at the same position (a tab bar at the top maps to the right, since tool
  windows cannot dock at the top).
- Tool window **⋮** menu → **Tab-Leiste verwenden**: hides the tool window and shows the tab bar at the
  tool window's current position. The tab placement is IDE-wide, so the switch applies to all open projects.
- Tool window title → **Gruppieren nach** → *Modul* / *Package / Verzeichnis* (combinable, saved per project).
  Below a source root the directory is shown as a dotted package path, otherwise relative to the content root.
- The tree follows the current editor. Single click shows a tab, double click or Enter opens it for good.
  With *Enable preview tab* on, the preview tab is shown in italics; double-clicking it or **Geöffnet lassen**
  in the ⋮ menu turns it into a regular tab.

## Status
Tool window with grouping, current-file tracking, simple preview handling and switching between tab bar and
tool window. Not yet: closing/pinning tabs from the tree, context menu, split editors.

## Privacy
The installed plugin uses only the IntelliJ Platform and bundles no libraries. It has no network access and no
telemetry, reads only file names, paths and modules the IDE already knows (never file contents), and stores its
settings locally (`.idea/workspace.xml`).

## Requirements
Only an internet connection is needed for development: the Gradle wrapper downloads Gradle, the IntelliJ
Platform 2025.3 SDK and, if missing, a JDK 21 on the first build.

## Build & run
```
./gradlew runIde        # start a sandbox IDE with the plugin
./gradlew test          # run tests
./gradlew buildPlugin   # ZIP in build/distributions
./gradlew verifyPlugin  # IntelliJ Plugin Verifier
```

Built with the [IntelliJ Platform Gradle Plugin 2.x](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html).
