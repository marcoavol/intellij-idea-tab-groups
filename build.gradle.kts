import org.jetbrains.changelog.Changelog
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.models.ProductRelease
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

plugins {
    id("java")
    id("org.jetbrains.intellij.platform")
    // Build-time only: turns CHANGELOG.md into the plugin's change notes. Nothing of it ends up in the plugin.
    id("org.jetbrains.changelog") version "2.5.0"
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")

    // https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-dependencies-extension.html
    intellijPlatform {
        intellijIdea(providers.gradleProperty("platformVersion"))
        testFramework(TestFrameworkType.Platform)
    }
}

intellijPlatform {
    pluginConfiguration {
        name = providers.gradleProperty("pluginName")
        version = providers.gradleProperty("pluginVersion")
        // The CHANGELOG.md entry of this version (or "Unreleased" while there is none), as HTML.
        changeNotes = provider {
            with(changelog) {
                renderItem(
                    (getOrNull(project.version.toString()) ?: getUnreleased())
                        .withHeader(false)
                        .withEmptySections(false),
                    Changelog.OutputType.HTML,
                )
            }
        }
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }

    pluginVerification {
        ides {
            // Oldest supported version: the IDE the plugin is compiled against (platformVersion), already downloaded.
            current()
            // Newest supported version: the latest IntelliJ IDEA release, looked up at build time. Not recommended(),
            // which also takes EAPs and RCs and downloads more IDEs than a GitHub runner has disk space for.
            latest {
                channels = listOf(ProductRelease.Channel.RELEASE)
            }
        }
    }
}

// The tests against a newer IntelliJ IDEA than the one the plugin is compiled against, for the weekly check of new
// releases (.github/workflows/new-ide.yml): ./gradlew testNewIde -PnewIdeVersion=<version>
intellijPlatformTesting {
    testIde {
        register("testNewIde") {
            version = providers.gradleProperty("newIdeVersion")
            testFramework(TestFrameworkType.Platform)
        }
    }
}

val githubRepositoryUrl = "https://github.com/marcoavol/intellij-idea-tab-groups"

// https://github.com/JetBrains/gradle-changelog-plugin
changelog {
    groups.empty()
    repositoryUrl = githubRepositoryUrl
}

tasks {
    withType<Test> {
        // Show the assertion messages and stack traces of failed tests in the build output, e.g. in CI.
        testLogging {
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }

    // A file name without spaces, so the GitHub release asset keeps its name and URL.
    buildPlugin {
        archiveBaseName = "tab-groups"
    }

    // Custom plugin repository for the GitHub releases: the IDE reads this file to find the plugin and its updates.
    // Generated from the patched plugin.xml, so ID, version, compatibility and texts always match the plugin.
    // https://plugins.jetbrains.com/docs/intellij/custom-plugin-repository.html
    register("updatePluginsXml") {
        group = "intellij platform"
        description = "Writes updatePlugins.xml for the GitHub release next to the plugin ZIP."
        val pluginXml = patchPluginXml.flatMap { it.outputFile }
        val zipName = buildPlugin.flatMap { it.archiveFileName }
        val releaseVersion = providers.gradleProperty("pluginVersion")
        val releaseUrl = githubRepositoryUrl
        val output = layout.buildDirectory.file("distributions/updatePlugins.xml")
        inputs.file(pluginXml)
        inputs.property("zipName", zipName)
        inputs.property("version", releaseVersion)
        outputs.file(output)
        doLast {
            val root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(pluginXml.get().asFile).documentElement
            fun child(tag: String) = (0 until root.childNodes.length).map { root.childNodes.item(it) }
                .filterIsInstance<Element>().firstOrNull { it.tagName == tag }
            fun attr(value: String) = value.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;")
            fun cdata(value: String?) = "<![CDATA[" + (value ?: "").trim() + "]]>"

            val id = child("id")!!.textContent.trim()
            val version = child("version")!!.textContent.trim()
            check(version == releaseVersion.get()) { "plugin.xml has version $version, expected ${releaseVersion.get()}" }
            // The screenshots in the description point to this version's tag, so they match the installed plugin.
            val description = child("description")?.textContent ?: ""
            Regex("""raw\.githubusercontent\.com/[^"]*?/(v[^/"]+)/""").findAll(description)
                .map { it.groupValues[1] }.filter { it != "v$version" }.toSet()
                .let { check(it.isEmpty()) { "plugin.xml description links to $it, expected v$version" } }
            val ideaVersion = child("idea-version")!!
            val untilBuild = ideaVersion.getAttribute("until-build")
            val untilAttribute = if (untilBuild.isEmpty()) "" else " until-build=\"${attr(untilBuild)}\""
            val url = "$releaseUrl/releases/download/v$version/${zipName.get()}"
            // Without it, the IDE knows no vendor for the plugin before it is installed.
            val vendor = child("vendor")!!
            val vendorUrl = vendor.getAttribute("url")
            val vendorElement = "<vendor" + (if (vendorUrl.isEmpty()) "" else " url=\"${attr(vendorUrl)}\"") + ">" +
                attr(vendor.textContent.trim()) + "</vendor>"

            output.get().asFile.writeText(
                """
                |<?xml version="1.0" encoding="UTF-8"?>
                |<plugins>
                |    <plugin id="${attr(id)}" url="${attr(url)}" version="${attr(version)}">
                |        <idea-version since-build="${attr(ideaVersion.getAttribute("since-build"))}"$untilAttribute/>
                |        <name>${attr(child("name")!!.textContent.trim())}</name>
                |        $vendorElement
                |        <description>${cdata(description)}</description>
                |        <change-notes>${cdata(child("change-notes")?.textContent)}</change-notes>
                |    </plugin>
                |</plugins>
                |""".trimMargin()
            )
        }
    }
}
