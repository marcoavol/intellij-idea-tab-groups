plugins {
    id("java")
    id("org.jetbrains.intellij.platform")
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

// Path to a locally installed IntelliJ IDEA 2025.3 (see README → Requirements), e.g. in ~/.gradle/gradle.properties:
//   localIdePath=/Applications/IntelliJ IDEA.app
val localIdePath: String = providers.gradleProperty("localIdePath").orNull
    ?: throw GradleException("Set 'localIdePath' to a local IntelliJ IDEA 2025.3 installation (see README → Requirements).")

/** The IDE's home directory; on macOS the libraries live in `<App>.app/Contents`. */
val localIdeHome: File = file(localIdePath).let { if (it.name.endsWith(".app")) it.resolve("Contents") else it }

java {
    toolchain {
        // Uses a locally installed JDK 21; Gradle does not download one.
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    // JUnit 4 as shipped with the local IDE, so nothing is downloaded for the tests.
    testImplementation(fileTree(localIdeHome.resolve("lib")) { include("junit4.jar", "hamcrest*.jar") })

    // https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-dependencies-extension.html
    intellijPlatform {
        local(localIdePath)
    }
}

intellijPlatform {
    // Code instrumentation would download extra compiler tools from JetBrains; nullability is checked by the IDE instead.
    instrumentCode = false

    pluginConfiguration {
        name = providers.gradleProperty("pluginName")
        version = providers.gradleProperty("pluginVersion")
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }
}
