# Tab Groups – IntelliJ IDEA plugin

Groups open editor tabs by **module** and **package/directory**, like the *Group By*
options in the TODO and Commit/Changes tool windows. Language-agnostic.

Entry point: the editor tabs' **⋮** menu → *Group Tabs By* → *Module* / *Package / Directory*.

## Status
Skeleton only: the menu entries and the persisted per-project setting exist;
the actual regrouping of tabs is not implemented yet.

## Build & run
Requires JDK 21 (Gradle toolchain downloads it if missing).

```
./gradlew runIde        # start a sandbox IDE with the plugin
./gradlew test          # run tests
./gradlew buildPlugin   # ZIP in build/distributions
./gradlew verifyPlugin  # IntelliJ Plugin Verifier
```

Built with the [IntelliJ Platform Gradle Plugin 2.x](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html).
