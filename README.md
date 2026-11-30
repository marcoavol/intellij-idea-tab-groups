# Tab Groups – IntelliJ IDEA plugin

Replaces the editor tab bar with a **Tab Groups** tool window that shows the open tabs as a tree, grouped by
**module** and **package/directory**, like the *Group By* options in the TODO and Commit/Changes tool windows.
Language-agnostic: it works for any file the IDE can open.

## Installation
Requires IntelliJ IDEA 2025.3 or newer.

**With automatic update notifications (recommended)**
1. Settings → **Plugins** → ⚙ → **Manage Plugin Repositories…**
2. Click **+**, enter
   `https://github.com/marcoavol/intellij-idea-tab-groups/releases/latest/download/updatePlugins.xml`
   and confirm with **OK**.
3. In the **Marketplace** tab, search for *Tab Groups*, click **Install** and restart the IDE.

The IDE then reports new versions like any other plugin update. To install them without asking, turn on
*Update plugins automatically* in Settings → Appearance & Behavior → System Settings → Updates.

**Without updates:** download the ZIP from the [latest release](https://github.com/marcoavol/intellij-idea-tab-groups/releases/latest),
then Settings → **Plugins** → ⚙ → **Install Plugin from Disk…** Plugins installed this way get no update
notifications.

To start, choose **Use Tab Groups** in the editor tabs' **⋮** menu (see below).

## Switching between tab bar and Tab Groups
- Editor tabs' **⋮** menu → **Use Tab Groups**: hides the tab bar (*Tab placement: None*) and shows the
  **Tab Groups** tool window at the same position. A tab bar at the top maps to the right, since tool windows
  cannot dock at the top.
- Tool window **⋮** menu → **Use Tab Bar**: hides the tool window and shows the tab bar at the tool window's
  current position. *Remove from Sidebar* in the same menu does the same, so the tabs never disappear.
- Choosing a *Tab placement* other than *None* in the Editor Tabs settings also hides the tool window; the tab bar
  stays where it was placed. The tab bar and the tool window are never shown together.
- The tool window's **⋮** menu also has the platform's **Configure Editor Tabs…**, which opens the Editor Tabs
  settings (see below), and **Keep Tab Open** for the preview tab.
- The tab placement is an IDE-wide setting, so the switch applies to all open projects. While the tab bar is used,
  the tool window is unavailable and has no sidebar button, and its tree is disposed with all its listeners, so the
  plugin does nothing in the background.

## The Tab Groups tool window

### Grouping

<img src="docs/screenshots/group-by.png" width="436" alt="Tab Groups tool window with the Group By menu open: Module and Package / Directory are checked, Flatten View is not. The tree shows the open tabs grouped by module and package, including External Libraries.">

- Tool window title → **Group By** → **Module** / **Package / Directory** (combinable, saved per project).
  Without either, the tabs are a flat list.
- Below a source root the directory is shown as a dotted package path, otherwise relative to the content root.
  Packages and directories are nested like in the TODO view (*package1 › package11*); levels without tabs of their
  own are compacted (*com.example*). **Flatten View** in the same menu shows them as one flat level instead.
- Files outside the modules are grouped like in the Project view: **External Libraries** (libraries and the JDK)
  and **Scratches and Consoles** (with the folders shown there, e.g. *Extensions/Database Tools and SQL/data*).
  Only files the Project view does not show go to *&lt;no module&gt;*.
- Order on every level: groups before tabs. Groups are always sorted by name (*File2* before *File10*), pinned
  groups first, then the project's groups, then the areas above, *&lt;no module&gt;* last. Tabs within a group follow
  the Editor Tabs settings: by name with *Sort tabs alphabetically* on, otherwise in the tab bar's order; pinned tabs
  first with *Keep pinned tabs on the left* on.
- With split editors, the tree has one top-level node per editor window (*Editor 1*, *Editor 2*, …).
- Each group shows the number of its tabs. Collapsed groups stay collapsed while the tree updates.

### Tabs
- The tree follows the current editor. A single click shows a tab and keeps the focus in the tree; double click or
  Enter opens it for good.
- The preview tab is shown in italics; double-clicking it or **Keep Tab Open** in the tool window's ⋮ menu turns it
  into a regular tab, as does editing it.
- Middle click, the **×** shown on hover or *Delete* closes a tab. Pinned tabs show a pin instead (click it to unpin).
- Tabs with unsaved changes show the tab bar's dot in place of the **×** (on the pin for pinned tabs).
- The tooltip shows the file's full path. Hovering a tab whose name is cut off shows its whole row, like the Project
  view: the **×** stays where it is and the row grows to the left, past the edge of the tool window if needed.
  Typing in the tree starts a speed search over tab and group names.

### Groups
- Groups have an **×** on hover too; it, *Delete*, the *Close* shortcut and **Close Group** in their context menu
  close all unpinned tabs of the group. Pinned tabs always stay open.
- **Pin Group** in a module or package group's context menu keeps the group at the top of its level and skips it
  when a parent group or several groups are closed. A pinned group shows a pin instead of the **×** (click it to
  unpin). It does not pin its tabs, and it is unpinned once its last tab is closed.
- A group gets a background colour if all its tabs share it (see *File Colors* below).
- A group name that does not fit stays cut off; hovering it shows no popup, so the expand arrow stays free.

### Context menus

<img src="docs/screenshots/group-context-menu.png" width="436" alt="Context menu of a module group: Close Group, Close Groups Above, Close Groups Below, Close Other Groups, Close All Groups, Close Unmodified Tabs in Group and Pin Group.">

- Right-clicking a tab opens the tab bar's own context menu for that tab, without selecting it (Close, Close Others,
  Close All, Pin, Split, Move to …, entries of other plugins, …). Only *Close All to the Left/Right* is replaced by
  **Close All Above/Below**, which follow the tree order and only close tabs of the same group.
- Right-clicking a group offers the tab bar's close options at group level: **Close Group**,
  **Close Groups Above/Below** (sibling groups on the same level), **Close Other Groups** and **Close All Groups**
  (both only within the group's editor window, like *Close Other Tabs*), **Close Unmodified Tabs in Group**, and
  **Pin Group** / **Unpin Group**. Pinned groups stay open with all of these, like pinned tabs.
- Right and middle clicks act on the clicked row, across its full width, and leave the selection unchanged.

## IDE settings the tool window follows
The tool window uses the same settings and sources as the editor tab bar wherever it can. Changes to these
settings take effect immediately.

While *Tab placement* is *None*, IntelliJ greys out most of the Editor Tabs settings. To change them, set
*Tab placement* to any position, change the settings, then set it back to *None*.

| Setting | Where | Effect in Tab Groups |
|---|---|---|
| *Tab placement* | Settings → Editor → General → Editor Tabs | Set by **Use Tab Groups** / **Use Tab Bar**; decides where the tool window or tab bar appears (see above). |
| *Show file icon* | Settings → Editor → General → Editor Tabs | Whether tabs show their file icon. |
| *Show file extension* | Settings → Editor → General → Editor Tabs | When off, tab names are shown without their extension. |
| *Show directory for non-unique file names* | Settings → Editor → General → Editor Tabs | Adds the directory to the names of open tabs with the same file name, as in the tab bar. |
| *Mark modified* | Settings → Editor → General → Editor Tabs | Tabs with unsaved changes show the modified dot. |
| *Show full path on mouse hover* | Settings → Editor → General → Editor Tabs | Whether the tooltip of a tab shows the file's full path. |
| *Close button position* | Settings → Editor → General → Editor Tabs | Only whether the **×** is shown: *None* hides the **×** of tabs and groups and the modified dot; pins stay. The position is not used; the **×** is always at the right end of the row. |
| *Sort tabs alphabetically* | Settings → Editor → General → Editor Tabs | On: tabs within a group by name. Off: in the tab bar's order, which *Open new tabs at the end* decides. Groups are sorted by name either way. |
| *Enable preview tab* | Settings → Editor → General → Editor Tabs | The preview tab is shown in italics and can be kept open (see above). |
| *Keep pinned tabs on the left* | Settings → Advanced Settings → Editor Tabs | Whether pinned tabs come first in their group. |
| *Use in Editor Tabs* | Settings → Appearance & Behavior → File Colors | Rows get the same background colours as the editor tabs, e.g. green for *Tests* and yellow for *Non-Project Files*, in the shades of the current theme, with the same space to the edges as the selection. |
| File status colours | Settings → Version Control → File Status Colors | Tab names are coloured by VCS status, e.g. blue for modified, green for added. |
| Errors colour | Settings → Editor → Color Scheme → General → Errors and Warnings → Error | Files with errors get a red wavy underline, like in the tab bar. |
| Keymap: *Close Tab* (by default ⌘W on macOS, Ctrl+F4 on Windows/Linux) | Settings → Keymap | Closes the selected tab, or the closable tabs of the selected group. |
| Keymap: *Delete* | Settings → Keymap | Closes the selected tab or group, like the **×**. |
| *Move focus to editor when Enter is pressed* | Settings → Advanced Settings → Project View | Whether Enter moves the focus to the editor or keeps it in the tree. |

Colours and names from other plugins are taken into account as well: tab titles from `EditorTabTitleProvider`s and
background and name colours from `EditorTabColorProvider`s, the same extension points the tab bar uses.

The tab bar's layout options have no counterpart in the tree, which shows every tab on a row of its own in the
tree's normal font: *Show tabs in one row*, *Hide tabs if there is no space*, *Show pinned tabs in a separate row*
and *Use small font for labels*.

## Compatibility
IntelliJ IDEA 2025.3 (build 253) or newer. The plugin depends only on the IntelliJ Platform, so other
IntelliJ-based IDEs should work as well; it is verified against IntelliJ IDEA only.

## Privacy
The installed plugin uses only the IntelliJ Platform and bundles no libraries. It has no network access and no
telemetry, reads only file names, paths and modules the IDE already knows (never file contents), and stores its
settings locally: the grouping options and pinned groups per project in `.idea/workspace.xml`. The view switch
changes only the IDE's own *Tab placement* setting.

## Development

### Requirements
Only an internet connection is needed: the Gradle wrapper downloads Gradle, the IntelliJ Platform 2025.3 SDK and,
if missing, a JDK 21 on the first build.

### Build & run
```
./gradlew runIde        # start a sandbox IDE with the plugin
./gradlew test          # run tests
./gradlew buildPlugin   # ZIP in build/distributions
./gradlew verifyPlugin  # IntelliJ Plugin Verifier (oldest and newest supported IDE)
```

GitHub Actions runs `test` and `buildPlugin` on every push to `main` and every pull request
(`.github/workflows/build.yml`). The slower `verifyPlugin` runs on every push to `main` and only for pull requests whose
title starts with `Release ` (also right after a rename to it).

### Releasing
1. In a pull request, raise `pluginVersion` in `gradle.properties` and change the tag in the screenshot URLs of the
   description in `plugin.xml` to it (`updatePluginsXml` fails otherwise). Move the *Unreleased* entries in
   `CHANGELOG.md` to a section for the new version (its entry becomes the plugin's change notes).
2. Merge it to `main`. That is the release: no tag to set by hand.

Once the *Build* workflow (tests and Plugin Verifier) has succeeded on `main`, `.github/workflows/release.yml` checks
whether the tag `v<version>` exists. If not, it builds the plugin, tags that commit and creates a GitHub release with
`tab-groups-<version>.zip` and `updatePlugins.xml`; pushes that keep the version change nothing. `updatePlugins.xml` is
generated by `./gradlew updatePluginsXml` from the patched `plugin.xml`, so ID, version, compatibility and texts
always match the plugin. IDEs that added the repository URL (see *Installation*) then report the update.

The release therefore follows the merge by about ten minutes, most of which the Plugin Verifier takes. If a release
did not run, start it by hand under *Actions › Release › Run workflow* (branch `main`). The workflow
only needs `contents: write` for its own `GITHUB_TOKEN`; it is set in the workflow file.

Built with the [IntelliJ Platform Gradle Plugin 2.x](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html).

## License
[MIT](LICENSE). Changes per version: [CHANGELOG.md](CHANGELOG.md).
