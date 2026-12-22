# Changelog

All notable changes to Tab Groups. The entry of the current version is shown as the plugin's change notes in the
IDE. Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.5.6]

### Changed

- *Pin Tab* and *Pin Group* are now one action in the keymap, **Pin Active Tab / Group**. By default it has the shortcut
  of the IDE's *Pin Active Tab* (*Other › Tabs*), and in the tree it pins the selected tab or group instead of the tab
  active in the editor. A shortcut assigned to one of the two before has to be assigned again.

### Fixed

- The tree shows right away when a tab is pinned or unpinned outside of it, with a shortcut or in the tab bar.
- After *Move to Another Changelist…* moved all files of a changelist, the notification no longer asks about its tabs
  if neither changelist has any.
- **Replace** now also leaves the other changelist without tabs if no tabs were ever saved for the emptied one, instead
  of doing nothing.

## [1.5.5]

### Fixed

- Creating a patch of another changelist, or committing one, no longer moves its saved tabs to the active changelist.
  The IDE makes that changelist active for a moment to run the checks before the commit; such automatic switches now
  keep the open tabs.

## [1.5.4]

### Changed

- The check and no-drop icons of a dragged row are now at its left end, before the tab or folder icon. The row no
  longer shows its × or pin while dragged.

## [1.5.3]

### Security

- Restoring the tabs of a changelist opens only files of the IDE's own file systems, the same ones it saves tabs of.
  A URL of another file system, e.g. `https://` in an edited workspace file, is not even looked up, so the plugin can
  never reach out to the network, also not through its stored settings.

### Changed

- The note at the top of the settings page no longer reads as if all settings there were shared with the Editor Tabs
  settings: only those that exist there are.

## [1.5.2]

### Changed

- Where a dragged row can be dropped, a check icon shows in it, in the place of the no-drop icon, so that a valid
  target is clear also where the line that marks it is hard to see, e.g. with dark themes.

## [1.5.1]

### Changed

- A dragged tab, group or editor window follows the mouse, as a tab does in the tab bar, so that the drag shows right
  away. Where it cannot be dropped, e.g. a pinned group among the other groups, a no-drop icon shows next to it.
- While a row is dragged, the rows that the mouse passes are no longer hovered, which flickered.

## [1.5.0]

### Added

- *Tab Order* and *Group Order* on the plugin's settings page, with the choices of *Sort By* in the Project view:
  *Name*, *Type* (tabs only), *Modification Time (Newest First)*, *Modification Time (Oldest First)*, and *Custom (Drag
  and Drop)*. A group's modification time is that of its tab changed last. The first values are taken over from the
  Project view; afterwards the settings are independent of it.
- *Folders Always on Top* in *Tab Order*: the tabs of a group come after its subgroups, otherwise before them.
- *Sort pinned groups first* in *Group Order* (on by default, as before).
- Dragging a group onto another group of the same level moves it there. The custom order of the groups is saved per
  project.
- Dragging an editor window onto another one moves all its tabs there, so that its split closes.
- The first drag of a tab or a group switches only its own order to *Custom*, keeping the order shown, and a
  notification offers to restore the sorting before.
- *Split Right/Down* and *Split and Move Right/Down* in the context menu of module and directory groups, between *Pin
  Group* and the close entries: the tabs of the group and its subgroups are opened in, or moved to, a new editor
  window, in their order and with their pins.

### Changed

- *Sort tabs alphabetically* is no longer on the plugin's settings page: *Tab Order* replaces it. After the update,
  *Tab Order* is *Custom* if it was off, so that the tabs keep the order of the tab bar.
- *Settings…* (gear) and *Move Tabs to Another Changelist…* (changelist icon) are now buttons in the
  tool window's title bar, next to *Group By*, instead of entries in its ⋮ menu.
- The description of *Pin Group* no longer promises that the group stays at the top, as that now depends on *Sort
  pinned groups first*.

### Fixed

- *Pin Tab* and the *Split* entries (*Split Right/Down*, *Split and Move Right/Down*) in a tab's context menu in the
  tree acted on the tab selected in its editor window instead of the clicked tab.

## [1.4.0]

### Added

- *Move Tabs to Another Changelist…* at the top of the tool window's ⋮ menu, while the tabs are saved per changelist:
  gives the open tabs and pinned groups to another changelist and closes them. In its dialog, *Add* adds them to the
  tabs saved for the other changelist, *Replace* (Enter) replaces those. The files stay in their changelist.
- *Hide default tab bar* at the top of *Appearance* on the plugin's settings page sets *Tab placement* to *None*.
  Turned off, the tab bar comes back on the side where the Tab Groups tool window is docked. The plugin hides the tab
  bar once, the first time it starts, also when updating from an earlier version.

### Changed

- The plugin description no longer shows screenshots, as they kept the text from wrapping in narrow plugin details.
  The link to GitHub at its end now also points there for screenshots. Its introduction is shorter, and the
  settings come last in its list, in one short sentence.
- While a group is selected, the current tab stays marked like an unfocused selection, as in the Project view, since
  selecting a group changes neither the tab nor the editor. With several editor windows, the tabs that the other
  windows show stay marked more faintly.

## [1.3.1]

### Changed

- The screenshots in the plugin description are shown one below the other, centred and at most 300 pixels wide, so
  that they fit into the narrowest plugin details and the text keeps wrapping.

### Fixed

- With themes or settings that place the expand arrow close to the left edge (such as compact tree indents), the
  background of a group started further left than those of its tabs, and the arrow stuck out of the file colours. All
  backgrounds now start at the same place, and the arrow sits as far inside the row as the × or pin on the right.

## [1.3.0]

### Added

- When *Move to Another Changelist…* moves all files of a changelist to another one, a notification asks what
  happens to its tabs: *Keep Separate*, *Replace* the tabs of the other changelist with them, or *Add* them to those.
  The notification stays until it is answered. *Always…*
  does the same and remembers the answer. Only while *Save and restore tabs per changelist* is on; the answer can be
  changed under *Changelists* on the plugin's settings page, where *Ask* brings the notification back.

## [1.2.1]

### Added

- More of the Editor Tabs settings that the tool window follows on the plugin's settings page: *Open new tabs at the
  end* and *Tab limit*, with a link to the Editor Tabs page for the rest of the *Closing Policy*.

### Changed

- The plugin's settings page is laid out like the Editor Tabs page: same section names, indents and spacing, *Open
  new tabs at the end* under *Opening Policy*. *Keep pinned tabs first* is now *Sort pinned tabs first*.
- *Pin Group* comes first in a group's context menu, so that an accidental second click right after the right click
  no longer closes the group.

### Fixed

- The plugin's settings page and the Editor Tabs and Advanced Settings pages now show each other's changes after
  *Apply* in the same Settings dialog. Before, a page shown earlier kept the old value, and *OK* could write it back.

### Removed

- *Keep Tab Open* in the tool window's ⋮ menu. Double-click the preview tab instead, as before.

## [1.2.0]

### Added

- Save and restore tabs per changelist, in Settings › Editor › General › Editor Tabs (Tab Groups), off by default.
  Activating another changelist saves the open tabs, with pinned tabs and pinned groups, for the previous one and
  restores those saved for the activated one, or starts with no tabs. Deleting the changelist or turning the setting
  off forgets the saved tabs. Stored locally per project in `.idea/workspace.xml`.

## [1.1.0]

### Added

- Settings › Editor › General › Editor Tabs (Tab Groups), right below Editor Tabs, also opened with *Tab Groups
  Settings…* in the tool window's ⋮ menu: the Editor Tabs settings the tool window follows in one place, IDE-wide.
  Among them *Prefer existing tab in inactive split pane* (Advanced Settings), which decides whether a file opens
  again in the current editor window or in the one that already shows it. They are the IDE's own settings, not
  copies, and can be changed there even while *Tab placement* is *None*.
- Detached editor windows (*Open in New Window*) get their own nodes, *Window 2*, *Window 3*, …, with their own icon,
  and their splits *Window 2 · Editor 1*, … Double click or Enter on one of their tabs brings the window to the
  front.
- With several editor windows, the tab that each of them shows is marked more faintly than the selection, as the
  tab bars mark it. The editor window nodes are bold, and a thin line separates the windows.
- Tabs can be sorted by drag and drop in the tool window, like in the tab bar, within their group, also in the flat
  list with all *Group By* options off. With *Sort tabs alphabetically* on, the first drag turns it off and keeps the
  order shown, with a notification to turn it back on.
- Tabs and whole module or package groups can be dragged onto any row of another editor window to move them there,
  pins included. Detached windows do not take drops yet, but tabs can be dragged out of them.

### Changed

- The tool window no longer replaces the tab bar: it is available in the sidebar right after the installation and
  can be used next to the tab bar. To use only the tool window, set *Tab placement* to *None* in the Editor Tabs
  settings; an existing *None* is kept. *Use Tab Groups* and *Use Tab Bar* are gone, and so is *Configure Editor
  Tabs…* in the tool window's ⋮ menu.
- The **×** is shown regardless of the Editor Tabs setting *Close button position*, always at the right end of the
  row.
- If the tabs are not grouped by module, the top packages are bold, as the modules are otherwise.
- Editor windows get a node only if more than one of them has tabs: an empty split no longer adds a level.
- Tabs of *External Libraries* and *Scratches and Consoles* are no longer placed after the other tabs of their group;
  only their groups come after the project's groups. A list without groups is sorted by name only, like the tab bar.

### Fixed

- The popup with the whole row of a tab that is cut off has the same rounded corners as the selection, no longer
  rounder ones.
- An editor window node keeps its own collapsed state when an earlier window closes, instead of taking over the
  state of the closed one.
- Dragging a tab in the tab bar shows the new order in the tool window right away.

## [1.0.10]

### Fixed

- The popup with the whole row of a tab that is cut off no longer has a frame. On macOS with a light theme the
  frame was cut off at the popup's rounded corners; the popup now has only the rounded corners of the system.

## [1.0.9]

### Changed

- Names are no longer cut off with "…". Like the Project view, the Tab Groups tool window scrolls horizontally if a
  name is longer than it is wide. The × stays at the right edge of the tool window, wherever it is scrolled to, and
  hovering a tab that is cut off there shows its whole row, like the Project view. Unlike there, it covers the whole
  width of the row like the selection and grows to the left from the ×, which stays where it is, also past the left
  edge of the tool window; only at the edge of the screen is the end of the name cut off. Clicks on it act on the
  row. Groups stay cut off.
- File colours (e.g. of *Non-Project Files*) keep the same space to the edges of the tool window as the selection.

### Fixed

- The plugin details show the ⋮ symbol instead of "#8942;", and the two screenshots no longer overlap.

## [1.0.8]

### Changed

- Module names are shown in bold in the Tab Groups tool window, so modules are easier to tell apart from each
  other and from packages.
- Package and directory names that do not fit into the tool window are cut off at the start instead of the end
  ("…tabgroups.settings"), so the part that tells them apart stays visible. The tooltip still shows the full name.

### Fixed

- Long names that were cut off with "…" could still end a few pixels past the right edge of the tool window,
  more so the deeper the row, so the × at the end of the row was partly hidden. They now end at the edge.
- A group could show the path of a tab as its tooltip. Groups now show their full name as tooltip only if it is
  cut off.

## [1.0.7]

### Changed

- The plugin uses a stable platform API instead of an experimental one to fit long names into the tool window
  when it is resized, and a current one instead of one that is deprecated from IntelliJ IDEA 2026.3 on. Nothing
  changes in how the plugin behaves.

## [1.0.6]

### Fixed

- A preview tab that was kept open outside the tool window, e.g. by a double click in the Project view, stayed in
  italics in the tool window until another tab was opened. It is now shown as a regular tab right away.

## [1.0.5]

### Fixed

- Choosing a tab placement other than "None" in *Configure Editor Tabs* while the Tab Groups tool window was used
  showed the tab bar and the tool window together. The tool window is now hidden then, like with *Use Tab Bar*.

## [1.0.4]

### Changed

- The screenshots in the plugin details stand side by side when there is room, and below each other otherwise.

## [1.0.3]

### Changed

- The plugin details in *Settings › Plugins* show two screenshots of the tool window. The IDE loads them from
  GitHub when the details are opened; the plugin itself still has no network access.

## [1.0.2]

### Fixed

- Tabs and groups with names longer than the tool window is wide kept their × out of sight. Such names are now cut
  off with "…", the × stays at the right edge, and the tooltip shows the full name.

### Changed

- The vendor links to the plugin's GitHub repository, and the plugin repository file names the vendor, so the IDE
  shows it before the plugin is installed as well.
- The description links to the source code, releases and issues on GitHub.

## [1.0.1]

### Changed

- While the tab bar is used, the Tab Groups tree is disposed with all its listeners, so the plugin does nothing in
  the background. *Use Tab Groups* creates it again.

## [1.0.0]

### Added

- Tab Groups tool window that shows the open editor tabs as a tree, grouped by module and package/directory, like
  the *Group By* options of the TODO and Commit/Changes tool windows. Works for any file type.
- Switch between the tab bar and the tool window: *Use Tab Groups* in the editor tabs' ⋮ menu, *Use Tab Bar* in the
  tool window's ⋮ menu.
- Nested package and directory groups with *Flatten View*, plus *External Libraries*, *Scratches and Consoles* and
  one node per split editor window.
- Close, pin and context menu actions for tabs and groups, matching the tab bar's own close options.
- Follows the IDE's Editor Tabs settings, file colours, VCS status colours and error highlighting.
