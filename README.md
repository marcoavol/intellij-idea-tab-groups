# Tab Groups – IntelliJ IDEA plugin

Groups open editor tabs by **module** and **package/directory**, like the *Group By*
options in the TODO and Commit/Changes tool windows. Language-agnostic.

## Usage
- Editor tabs' **⋮** menu → **Use Tab Groups**: hides the tab bar (*Tab placement: None*) and shows
  the **Tab Groups** tool window at the same position (a tab bar at the top maps to the right, since tool
  windows cannot dock at the top).
- Tool window **⋮** menu → **Use Tab Bar**: hides the tool window and shows the tab bar at the
  tool window's current position. The tab placement is IDE-wide, so the switch applies to all open projects.
  While the tab bar is used, the tool window is unavailable and has no sidebar button.
  *Remove from Sidebar* in the same menu does the same as **Use Tab Bar**, so the tabs never disappear.
  The same menu also has the platform's **Configure Editor Tabs…**, which opens Settings → Editor → Editor Tabs.
- Tool window title → **Group By** → *Module* / *Package / Directory* (combinable, saved per project).
  Below a source root the directory is shown as a dotted package path, otherwise relative to the content root.
  Packages and directories are nested like in the TODO view (*package1 › package11*); levels without tabs of their
  own are compacted (*com.example*). **Flatten View** in the same menu shows them as one flat level instead.
  Files outside the modules are grouped like in the Project view: **External Libraries** (libraries and the JDK)
  and **Scratches and Consoles** (with the folders shown there, e.g. *Extensions/Database Tools and SQL/data*).
  Only files the Project view does not show go to *&lt;no module&gt;*. On every level, also when grouping by
  package / directory only, the project's groups come first, then these areas, and *&lt;no module&gt;* last.
- Rows get the same background colours as the editor tabs, from the same source: the File Colors settings
  (Settings → Appearance & Behavior → File Colors, with *Use in Editor Tabs* on), e.g. green for *Tests* and
  yellow for *Non-Project Files* in the shades of the current theme, plus colours from other plugins.
  A group gets the colour if all its tabs share it.
- The tree follows the current editor. Single click shows a tab, double click or Enter opens it for good.
  With *Enable preview tab* on, the preview tab is shown in italics; double-clicking it or **Keep Tab Open**
  in the ⋮ menu turns it into a regular tab.
- Closing and pinning work like in the tab bar: middle click, the **×** shown on hover or *Delete* closes a tab;
  pinned tabs show a pin (click it to unpin) and come first in their group (see below). With *Mark modified* on
  (Settings → Editor → Editor Tabs), tabs with unsaved changes show the tab bar's blue dot.
  Tab names are coloured like in the tab bar: VCS file status (e.g. blue for modified), colours from other plugins
  and a red wavy underline for files with errors.
- The tree follows these settings of Settings → Editor → Editor Tabs like the tab bar does: *Show file icon*,
  *Show file extension*, *Show directory for non-unique file names* (only open tabs count, as with a visible tab bar),
  *Mark modified*, *Show full path on mouse hover* and *Close button position* (*None* hides the **×** of tabs and
  groups, pins stay; *Left* is shown like *Right*). With *Sort tabs alphabetically* off, the tabs of each group follow
  the tab bar's order (e.g. *Open new tabs at the end*), groups stay sorted by name. *Keep pinned tabs on the left*
  (Advanced Settings → Editor Tabs) decides whether pinned tabs come first. While the tab bar is hidden, IntelliJ
  greys out most of the appearance settings: to change them, set *Tab placement* to a position, change them and set
  it back to *None*.
- Right-clicking a tab opens the tab bar's own context menu for that tab without selecting it (Close, Close Others, Close All, Pin, Split, …),
  except that *Close All to the Left/Right* is replaced by **Close All Above/Below**, which follow the
  tree order and only close tabs of the same group.
- Groups have an **×** on hover too; it, *Delete* and **Close Group** in their context menu close all
  unpinned tabs of the group. Pinned tabs always stay open.
- The context menu of a group also offers the tab bar's other close options at group level:
  **Close Groups Above/Below** (sibling groups on the same level), **Close Other Groups** and **Close All Groups**
  (both only within the group's editor window, like *Close Other Tabs*) and **Close Unmodified Tabs in Group**.
  Like pinned tabs, pinned groups (see below) stay open with all of these.
- **Pin Group** in a module or package group's context menu keeps the group at the top of its level and skips it
  when a parent group or several groups are closed. A pinned group shows a pin instead of the **×** (click it to unpin). It does not
  pin its tabs, and it is unpinned once its last tab is closed. Pinned groups are stored in the project's local
  workspace file only.
- With split editors, the tree has one top-level node per editor window (*Editor 1*, *Editor 2*, …).

## Status
Tool window with grouping, current-file tracking, simple preview handling, closing/pinning, the tab context menu,
split editors and switching between tab bar and tool window.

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

GitHub Actions runs `test`, `buildPlugin` and `verifyPlugin` on every pull request (`.github/workflows/build.yml`).

Built with the [IntelliJ Platform Gradle Plugin 2.x](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html).
