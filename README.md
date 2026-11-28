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
The plugin uses only the IntelliJ Platform and adds no libraries. It has no network access and no telemetry,
reads only file names, paths and modules the IDE already knows (never file contents), and stores its settings
locally (`.idea/workspace.xml`).

## Requirements
The build downloads nothing from the internet except, once, the Gradle plugins listed below. Install locally:

| What | Version | Notes |
|---|---|---|
| JDK | 21 | Found by Gradle's toolchain detection (e.g. via `JAVA_HOME` or a standard install location). |
| Gradle | 9.x | Local installation; the project has no Gradle wrapper. In IDEA: *Settings → Build Tools → Gradle → Distribution: Local installation*. |
| IntelliJ IDEA | 2025.3 (build 253) | Used as the platform to compile against, for tests (its bundled `lib/junit4.jar`) and for `runIde`. |

Point the build to the local IDE in `~/.gradle/gradle.properties` (or pass `-PlocalIdePath=…`):

```
# macOS
localIdePath=/Applications/IntelliJ IDEA.app
# Windows (backslashes doubled)
#localIdePath=C:\\Program Files\\JetBrains\\IntelliJ IDEA 2025.3
# Linux
#localIdePath=/opt/idea-IU-253
```

**One-time download:** Gradle resolves the build plugins `org.jetbrains.intellij.platform` and
`org.jetbrains.intellij.platform.settings` (2.20.1) from the Gradle Plugin Portal and caches them in
`~/.gradle`. After that, every build works with `--offline`.

The IntelliJ Platform Gradle Plugin's update check and source downloads are turned off in `gradle.properties`,
and code instrumentation (which would download compiler tools) is disabled in `build.gradle.kts`.

## Build & run
```
gradle runIde        # start a sandbox IDE (the local IDEA) with the plugin
gradle test          # run tests
gradle buildPlugin   # ZIP in build/distributions
```
Add `--offline` once the Gradle plugins are cached.

Built with the [IntelliJ Platform Gradle Plugin 2.x](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html).
