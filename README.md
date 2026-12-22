# Tab Groups – IntelliJ IDEA plugin

**Tab Groups** organizes the open editor tabs as a tree in its own tool window, with options to group them by
**module** and/or **package / directory**. Language-agnostic: it works for any file type the IDE can open.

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

After the installation, the **Tab Groups** tool window is in the right sidebar. Like any tool window, it can be
moved, hidden or removed from the sidebar (and shown again with *View › Tool Windows › Tab Groups*).

## Tab bar and Tab Groups

- The tool window is independent of the editor tab bar: both can be used side by side. As most users need only one
  of them, the plugin hides the tab bar the first time it starts (*Tab placement: None*). **Hide default tab bar** on
  the plugin's settings page shows it again, on the side where the tool window is docked; other placements are set in
  the Editor Tabs settings.
- The gear **Settings…** in the tool window's title bar opens the plugin's settings (see below).
- While the tool window is hidden, its tree is not updated; it catches up as soon as it is shown.

## The Tab Groups tool window

### Grouping

<img src="docs/screenshots/group-by.png" width="387" alt="Tab Groups tool window with the title actions Move Tabs to Another Changelist, Group By and Settings, and the Group By menu open: Module and Package / Directory are checked, Flatten View is not. The tree shows the open tabs grouped by module and package.">

- Tool window title → **Group By** → **Module** / **Package / Directory** (combinable, saved per project).
  Without either, the tabs are a flat list.
- Below a source root the directory is shown as a dotted package path, otherwise relative to the content root.
  Packages and directories are nested like in the TODO view (*package1 › package11*); levels without tabs of their
  own are compacted (*com.example*). **Flatten View** in the same menu shows them as one flat level instead.
- Files outside the modules are grouped like in the Project view: **External Libraries** (libraries and the JDK)
  and **Scratches and Consoles** (with the folders shown there, e.g. *Extensions/Database Tools and SQL/data*).
  Only files the Project view does not show go to *&lt;no module&gt;*.
- Order on every level: *Tab Order* and *Group Order* on the settings page offer the choices of *Sort By* in the
  Project view, with the same names and the same effect, but set on their own:
  - *Name* sorts in natural order (*File2* before *File10*). *Type* sorts tabs by file type as the Project view does
    (e.g. *.htm* with *.html*), then by name; groups have no type, so *Group Order* does not offer it.
    *Modification Time (Newest First)* and *(Oldest First)* sort by the file's modification time, a group by that of
    its tab changed last, then by name.
  - *Custom (Drag and Drop)* keeps the order they were dragged into: for tabs the tab bar's order (sorted by name
    while the tab bar's *Sort tabs alphabetically* is on), for groups the plugin's own, saved per project.
  - Unless the groups are in their custom order, the project's groups come first, then the areas above,
    *&lt;no module&gt;* last, as in the Project view.
  - *Folders Always on Top* in *Tab Order*: the tabs of a group come after its subgroups, otherwise before them.
  - Pinned tabs come first with *Sort pinned tabs first* (Advanced Settings: *Keep pinned tabs on the left*), pinned
    groups with *Sort pinned groups first* (on by default).
  - The first time, *Sort By* and *Folders Always on Top* are taken over from the Project view of the project the
    plugin starts in; afterwards they are independent of it.
- With several editor windows, the tree has one top-level node per editor window (see *Multiple windows*).
- Each group shows the number of its tabs. Collapsed groups stay collapsed while the tree updates.

### Tabs
- The tree follows the current editor. A single click shows a tab and keeps the focus in the tree; double click or
  Enter opens it for good.
- The preview tab is shown in italics; double-clicking it turns it into a regular tab, as does editing it.
- Middle click, the **×** shown on hover or *Delete* closes a tab. Pinned tabs show a pin instead (click it to unpin).
  The **×** and the pin are always at the right end of the row.
- The shortcut of *Pin Active Tab* (keymap: *Other › Tabs*, none by default) pins or unpins the tab or group selected in
  the tree, and the active tab while the focus is in the editor. *Plugins › Tab Groups › Pin Active Tab / Group* in the
  keymap gives the tree a shortcut of its own.
- Tabs with unsaved changes show the tab bar's dot in place of the **×** (on the pin for pinned tabs).
- The tooltip shows the file's full path. Hovering a tab whose name is cut off shows its whole row, like the Project
  view: the **×** stays where it is and the row grows to the left, past the edge of the tool window if needed.
  Typing in the tree starts a speed search over tab and group names.
- Dragging a tab onto another tab of the same group moves it there, like in the tab bar, which takes over the new
  order; a line shows where it lands. Tabs stay within their group (see *Multiple windows* for other editor
  windows) and, with *Keep pinned tabs on the left* on, pinned and unpinned tabs stay apart. Unless *Tab Order* is
  already *Custom*, the first drag switches it to *Custom*: every tab bar takes the order the tree shows, and a
  notification offers to restore the sorting before. A drag also turns off the tab bar's *Sort tabs alphabetically*,
  as a drag in the tab bar does. Drags in the tab bar show in the tree right away.

### Groups
- Groups have an **×** on hover too; it, *Delete*, the *Close* shortcut and **Close Group** in their context menu
  close all unpinned tabs of the group. Pinned tabs always stay open.
- **Pin Group** in a module or package group's context menu skips the group when a parent group or several groups
  are closed and, with *Sort pinned groups first* on, keeps it at the top of its level. A pinned group shows a pin
  instead of the **×** (click it to unpin). It does not pin its tabs, and it is unpinned once its last tab is closed.
- Dragging a group onto another group of the same level moves it there; a line above or below that group and its
  rows shows where it lands. Groups stay within their level and, with *Sort pinned groups first* on, pinned and
  unpinned groups stay apart. Unless *Group Order* is already *Custom*, the first drag switches it to *Custom*, as
  for tabs: the groups keep the order they show, and a notification offers to restore the sorting before; the tabs
  keep their own setting. The custom order is saved per project and is the same in every editor window. It holds the
  groups shown at the last drag; groups opened later, or again, come last on their level, by name.
- A group gets a background colour if all its tabs share it (see *File Colors* below).
- A group name that does not fit stays cut off; hovering it shows no popup, so the expand arrow stays free.
- Selecting a group changes neither the tab nor the editor, so the current tab stays marked like an unfocused
  selection, as in the Project view.

### Multiple windows
- As soon as more than one editor window has tabs, each gets a top-level node: the splits of the main window are
  *Editor 1*, *Editor 2*, …, a detached window (*Open in New Window*) is *Window 2*, *Window 3*, … with its own icon,
  and the splits of a detached window are *Window 2 · Editor 1*, … The windows come in the order in which they were
  opened, like for *Next Splitter*. A window without tabs gets no node.
- Editor window nodes are bold, like the modules below them, and a thin line separates the windows.
- The tab that each other editor window shows is marked more faintly than the current tab, as each tab bar marks
  its own; the selection is the tab of the current editor window, where the IDE opens the next file. A file that is already
  open in another editor window opens there instead, unless *Prefer existing tab in inactive split pane* is off on
  the settings page; then it opens in the current one again, e.g. to keep a second copy as a reference.
- Double click or Enter on a tab of a detached window also brings that window to the front; a single click does not,
  so the tree stays visible.
- Dragging a tab or a module or package group onto any row of another editor window moves its tabs there, like
  dragging a tab to another tab bar; a frame marks that window's rows. Each tab opens where the IDE opens new tabs,
  keeps its pin and closes in its own window; the first one is then selected. A detached window does not take drops
  (drag the tab in the tab bar instead), but tabs can be dragged out of it. A window without tabs has no node to
  drop on.
- Dragging an editor window's node onto another editor window moves all its tabs there in the same way, so that its
  split closes.
- A file opened from the Project view goes to the editor window of the tab last selected in the tree, as the IDE
  opens it in the current editor window.
- A window node keeps its collapsed state when an earlier window closes and the labels move up.
- The tool window stays in the main window: detached windows have no tool windows of their own. Close and group
  actions act within the editor window of the clicked row, also in a detached window.

### Context menus

<img src="docs/screenshots/group-context-menu.png" width="387" alt="Context menu of a module group: Pin Group, then Split Right, Split and Move Right, Split Down and Split and Move Down, then Close Group, Close Groups Above, Close Groups Below, Close Other Groups, Close All Groups and Close Unmodified Tabs in Group."> <img src="docs/screenshots/tab-context-menu.png" width="387" alt="Context menu of a tab: the tab bar's own entries, with Close All Above and Close All Below instead of Close All to the Left and Right, and the plugin's own Split and Pin Tab entries.">

- Right-clicking a tab opens the tab bar's own context menu for that tab, without selecting it (Close, Close Others,
  Close All, Pin, Split, Move to …, entries of other plugins, …). *Close All to the Left/Right* is replaced by
  **Close All Above/Below**, which follow the tree order and only close tabs of the same group. *Pin Tab* and the
  *Split* entries are the plugin's own, so that they act on the clicked tab and not on the selected one.
- Right-clicking a group offers **Pin Group** / **Unpin Group** first, so that an accidental second click does not
  close the group, then **Split Right/Down** and **Split and Move Right/Down** for all tabs of the group and its
  subgroups (moving needs another tab to stay in the editor window), then the tab bar's close options at group level:
  **Close Group**, **Close Groups Above/Below** (sibling groups on the same level), **Close Other Groups** and **Close
  All Groups** (both only within the group's editor window, like *Close Other Tabs*) and **Close Unmodified Tabs in
  Group**. Pinned groups stay open with all of these, like pinned tabs.
- Right and middle clicks act on the clicked row, across its full width, and leave the selection unchanged.

## Settings

<img src="docs/screenshots/settings.png" width="440" alt="Settings page Editor Tabs (Tab Groups), upper part: the sections Appearance, Tab Order (Sort tabs by Name, Type, Modification Time or Custom, Folders Always on Top, Sort pinned tabs first) and Group Order (the same without Type, Sort pinned groups first)."> <img src="docs/screenshots/settings-continued.png" width="440" alt="Settings page Editor Tabs (Tab Groups), lower part: the sections Group Order, Opening Policy, Closing Policy (Tab limit and a link to Editor Tabs) and Changelists.">

Settings → Editor → General → **Editor Tabs (Tab Groups)**, right below *Editor Tabs*, or the gear **Settings…** in the
tool window's title bar. The page brings together the Editor Tabs settings that the tool window follows, in the same
sections and spacing as on *Editor Tabs*, and adds the plugin's own settings:

- **Appearance:** *Show file icon*, *Show file extension*, *Show directory for non-unique file names*, *Mark
  modified*, *Show full path on mouse hover*.
- **Tab Order:** *Name*, *Type*, *Modification Time (Newest First)*, *Modification Time (Oldest First)* or *Custom
  (drag and drop)*, and *Folders Always on Top*, the plugin's own settings, and *Sort pinned tabs first* (Advanced
  Settings: *Keep pinned tabs on the left*).
- **Group Order:** the same choices without *Type*, and *Sort pinned groups first*, the plugin's own settings.
  The order settings are explained under *Grouping*. They apply to the whole IDE and are stored locally only. After an
  update from an earlier version, *Tab Order* starts on *Custom* if *Sort tabs alphabetically* was off, so that the
  tabs keep their order.
- **Opening Policy:** *Open new tabs at the end*, *Enable preview tab*, *Prefer existing tab in inactive split pane* (Advanced Settings: *When
  navigating to a file, prefer selecting existing tab in inactive split pane*).
- **Closing Policy:** *Tab limit*. The rest of it, *When tabs exceed the limit* and *When the current tab is closed,
  activate*, is only on the Editor Tabs page (the IDE offers no public API for it); a link leads there.
- **Changelists:** *Save and restore tabs per changelist* and what happens to the tabs when all files of a changelist
  are moved to another one, the plugin's own settings (see below).

The Editor Tabs settings are not copies: the page shows and changes the IDE's own settings, so a change there also
applies to the tab bar, and the other way round. They apply to the whole IDE. Unlike the Editor Tabs page, which
greys most of them out while *Tab placement* is *None*, this page always lets you change them. What each of them does
in the tool window is listed under *IDE settings the tool window follows*.

### Tabs per changelist
*Save and restore tabs per changelist* on the same page (off by default) gives each changelist its own tabs:
activating another changelist saves the open tabs for the previous one, with pinned tabs and pinned groups, and
restores those saved for the activated one, or starts with no tabs if it has none. The setting applies to the whole
IDE; the tabs are saved per project. The currently open tabs can also be moved to another changelist independently
(see below).
- Deleting a changelist forgets its saved tabs, and turning the setting off forgets all of them. To start a
  changelist afresh, close its tabs.
- Changelists are found by their ID, so renaming one keeps its tabs. Moved or renamed files stay in the saved tabs;
  deleted ones are skipped.
- The preview tab and tabs without a file (e.g. diffs) are not saved. Tabs of detached editor windows (*Open in New
  Window*) are restored in the main window, and the saved editor windows go to the splits that are open, by
  position: further ones go to the last split.
- When *Move to Another Changelist…* moves all files of a changelist to another one, a notification asks what happens
  to its tabs (not after drag and drop, and not if neither changelist has tabs):
  - **Keep Separate** leaves the tabs of both as they are, **Replace** replaces the tabs of the other changelist with
    them, **Add** adds them to those. **Always…** offers the same and remembers the answer.
  - The notification stays until it is answered or closed (*Settings › Appearance & Behavior › Notifications*, *Tab
    Groups: tabs of moved changelist files*).
  - The tabs that move are the open ones if the emptied changelist is active, which stay open, otherwise its saved
    ones. They go to the open tabs if the other changelist is active, otherwise to its saved tabs. If there are none
    to move, **Replace** leaves the other changelist without tabs, so that it starts afresh.
  - *When all files are moved to another changelist, how should their tabs be handled* on the settings page changes
    the remembered answer; *Ask* (the default) brings the notification back.
- *Move Tabs to Another Changelist…*, the changelist icon left of *Group By* in the tool window's title bar, gives
  the open tabs and pinned groups to another changelist and closes them, so that the active changelist starts afresh.
  Its files stay where they are. It is greyed out while there is no other changelist. In the dialog, **Replace**
  replaces the tabs saved for the other changelist, **Add** adds them to those.
- Changelists linked to a task of *Tools › Tasks & Contexts* already restore the IDE's own saved context; use one or
  the other for such changelists.
- Not available while changelists are turned off, e.g. when Git's staging area is used.

## IDE settings the tool window follows
The tool window uses the same settings and sources as the editor tab bar wherever it can. Changes to these
settings take effect immediately.

| Setting | Where | Effect in Tab Groups |
|---|---|---|
| *Show file icon* | Settings → Editor → General → Editor Tabs | Whether tabs show their file icon. |
| *Show file extension* | Settings → Editor → General → Editor Tabs | When off, tab names are shown without their extension. |
| *Show directory for non-unique file names* | Settings → Editor → General → Editor Tabs | Adds the directory to the names of open tabs with the same file name, as in the tab bar. |
| *Mark modified* | Settings → Editor → General → Editor Tabs | Tabs with unsaved changes show the modified dot. |
| *Show full path on mouse hover* | Settings → Editor → General → Editor Tabs | Whether the tooltip of a tab shows the file's full path. |
| *Sort By*, *Folders Always on Top* | Project view → ⋮ → Sort By | Only the first values of *Tab Order*, *Group Order* and *Folders Always on Top* on the plugin's settings page, which are independent afterwards. |
| *Sort tabs alphabetically* | Settings → Editor → General → Editor Tabs | With *Tab Order* on *Custom*: on, tabs within a group by name, as the tab bar shows them; off, in the tab bar's order, which *Open new tabs at the end* decides. Dragging a tab in the tree turns it off, like in the tab bar. |
| *Open new tabs at the end* | Settings → Editor → General → Editor Tabs | With *Tab Order* on *Custom* and *Sort tabs alphabetically* off: new tabs come last in their group, otherwise right after the selected tab, as in the tab bar. |
| *Enable preview tab* | Settings → Editor → General → Editor Tabs | The preview tab is shown in italics; double-clicking or editing it makes it a regular tab. |
| *When navigating to a file, prefer selecting existing tab in inactive split pane* | Settings → Advanced Settings → Editor Tabs | Whether a file that is already open in another editor window opens there or in the current one (see *Multiple windows*). |
| *Tab limit*, *When tabs exceed the limit* | Settings → Editor → General → Editor Tabs | Opening more tabs than the limit in an editor window closes tabs there, which then leave the tree as well. |
| *When the current tab is closed, activate* | Settings → Editor → General → Editor Tabs | Which tab is selected when the selected tab is closed, also from the tree. |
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
settings locally: the grouping options, pinned groups, the custom group order and the tabs saved per changelist per
project in `.idea/workspace.xml`, and the order and changelist settings in the IDE's options directory
(`tabGroups.xml`, not synced with Settings Sync). The saved tabs are the files' paths (as URLs); the keys of pinned
and custom-ordered groups hold their module and package or directory, for files outside the project its full path.
Restoring saved tabs opens only files of the IDE's own file systems, never a network address. The plugin writes no
log. The settings page otherwise changes only the IDE's own Editor Tabs settings.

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
./gradlew testNewIde -PnewIdeVersion=2026.2  # run tests in a newer IDE than the one compiled against
```

GitHub Actions runs `test` and `buildPlugin` on every push to `main` and every pull request
(`.github/workflows/build.yml`). The slower `verifyPlugin` runs on every push to `main` and only for pull requests whose
title starts with `Release ` (also right after a rename to it).

Every Monday, `.github/workflows/new-ide.yml` runs the tests and the Plugin Verifier against the latest IntelliJ IDEA
release, so a new release that breaks the plugin is noticed without a push. If the check fails, the workflow opens an
issue *Not compatible with IntelliJ IDEA <version>*. As the plugin sets no `until-build`, a passing check needs no
change and no release. Start it by hand under *Actions › New IDE › Run workflow*, also to re-enable it after GitHub
paused it for 60 days without activity in the repository.

### Releasing
1. In a pull request, raise `pluginVersion` in `gradle.properties` and move the *Unreleased* entries in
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

The workflows use the actions by commit SHA (with the tag in a comment), so a moved tag cannot change what runs with
write access; Dependabot (`.github/dependabot.yml`) proposes their updates once a month, all in one pull request.
`setup-gradle` uses its open-source caching (`cache-provider: basic`), not the closed-source default of v6. The Gradle
wrapper checks the downloaded distribution against `distributionSha256Sum` in `gradle-wrapper.properties`: when
raising the Gradle version, take the checksum of the *-bin* ZIP from [gradle.org/release-checksums](https://gradle.org/release-checksums/).

Built with the [IntelliJ Platform Gradle Plugin 2.x](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html).

## License
[MIT](LICENSE). Changes per version: [CHANGELOG.md](CHANGELOG.md).
