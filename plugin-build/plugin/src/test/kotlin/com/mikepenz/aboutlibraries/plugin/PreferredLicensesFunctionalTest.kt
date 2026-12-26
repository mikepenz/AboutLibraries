package com.mikepenz.aboutlibraries.plugin

import groovy.json.JsonSlurper
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * Tests for `license.preferredLicenses` / `license.preferredLicensesPerLibrary`.
 *
 * Uses generated modules in a local Maven repository, to have full control over the declared licenses.
 */
class PreferredLicensesFunctionalTest {

    @TempDir
    lateinit var projectDir: File

    @BeforeEach
    fun setupModules() {
        publishModule("com.example", "dual", APACHE, GPL)
        publishModule("com.other", "single", MIT)
    }

    @Test
    fun `without preference all licenses are kept`() {
        val output = export("")

        assertEquals(setOf("Apache-2.0", "GPL-2.0-only"), output.licensesOf("com.example:dual"))
        assertEquals(setOf("Apache-2.0", "GPL-2.0-only", "MIT"), output.licenseKeys())
    }

    @Test
    fun `first matching preference wins and unused licenses are removed`() {
        val output = export("""preferredLicenses.addAll("BSD-3-Clause", "apache-2.0", "GPL-2.0-only")""")

        assertEquals(setOf("Apache-2.0"), output.licensesOf("com.example:dual"))
        assertEquals(setOf("MIT"), output.licensesOf("com.other:single"))
        assertEquals(setOf("Apache-2.0", "MIT"), output.licenseKeys())
    }

    @Test
    fun `order of the preference is respected`() {
        val output = export("""preferredLicenses.addAll("GPL-2.0-only", "Apache-2.0")""")

        assertEquals(setOf("GPL-2.0-only"), output.licensesOf("com.example:dual"))
    }

    @Test
    fun `library without a matching preference keeps all licenses`() {
        val output = export("""preferredLicenses.addAll("MIT")""")

        assertEquals(setOf("Apache-2.0", "GPL-2.0-only"), output.licensesOf("com.example:dual"))
    }

    @Test
    fun `per library preference replaces the global one`() {
        val output = export(
            """
            preferredLicenses.addAll("Apache-2.0")
            preferredLicensesPerLibrary.put("com.example:dual", listOf("GPL-2.0-only"))
            """
        )

        assertEquals(setOf("GPL-2.0-only"), output.licensesOf("com.example:dual"))
    }

    @Test
    fun `empty per library preference by groupId keeps all licenses`() {
        val output = export(
            """
            preferredLicenses.addAll("Apache-2.0")
            preferredLicensesPerLibrary.put("com.example", emptyList())
            """
        )

        assertEquals(setOf("Apache-2.0", "GPL-2.0-only"), output.licensesOf("com.example:dual"))
    }

    @Test
    fun `requested additional licenses are kept even if not preferred`() {
        val output = export(
            """
            preferredLicenses.addAll("Apache-2.0")
            additionalLicenses.addAll("GPL-2.0-only")
            """
        )

        assertEquals(setOf("Apache-2.0", "GPL-2.0-only", "MIT"), output.licenseKeys())
    }

    @Test
    fun `preference matches license names and URLs ignoring case`() {
        publishModule(
            "com.example", "dual",
            "Example License A" to "https://example.com/a",
            "Example License B" to "https://example.com/b",
        )

        val byName = export("""preferredLicenses.addAll("example license b")""")
        assertEquals(listOf("Example License B"), byName.licenseNamesOf("com.example:dual"))

        val byUrl = export("""preferredLicenses.addAll("HTTPS://EXAMPLE.COM/A")""")
        assertEquals(listOf("Example License A"), byUrl.licenseNamesOf("com.example:dual"))
    }

    @Test
    fun `per library preference by uniqueId wins over groupId`() {
        val output = export(
            """
            preferredLicensesPerLibrary.put("com.example", listOf("Apache-2.0"))
            preferredLicensesPerLibrary.put("com.example:dual", listOf("GPL-2.0-only"))
            """
        )

        assertEquals(setOf("GPL-2.0-only"), output.licensesOf("com.example:dual"))
    }

    @Test
    fun `licenses added by a config override can be preferred`() {
        File(projectDir, "config/libraries").mkdirs()
        File(projectDir, "config/libraries/single.json")
            .writeText("""{ "uniqueId": "com.other:single", "licenses": ["Apache-2.0"] }""")

        val output = export(
            """preferredLicenses.addAll("Apache-2.0")""",
            extraConfig = """collect { configPath = file("config") }""",
        )

        assertEquals(setOf("Apache-2.0"), output.licensesOf("com.other:single"))
        assertEquals(setOf("Apache-2.0"), output.licenseKeys())
    }

    @Test
    fun `changing the preference re-runs the export`() {
        val first = export("""preferredLicenses.addAll("Apache-2.0")""")
        assertEquals(setOf("Apache-2.0"), first.licensesOf("com.example:dual"))

        val second = export("""preferredLicenses.addAll("GPL-2.0-only")""")
        assertEquals(setOf("GPL-2.0-only"), second.licensesOf("com.example:dual"))
    }

    @Test
    fun `strict mode fails for a multi licensed library without preference`() {
        writeProject(
            """
            allowedLicenses.addAll("Apache-2.0", "MIT")
            strictMode = com.mikepenz.aboutlibraries.plugin.StrictMode.FAIL
            """
        )

        val result = runner().buildAndFail()

        assertTrue(result.output.contains("GPL-2.0-only"), result.output)
    }

    @Test
    fun `strict mode only validates the preferred license`() {
        val output = export(
            """
            preferredLicenses.addAll("Apache-2.0")
            allowedLicenses.addAll("Apache-2.0", "MIT")
            strictMode = com.mikepenz.aboutlibraries.plugin.StrictMode.FAIL
            """
        )

        assertEquals(setOf("Apache-2.0"), output.licensesOf("com.example:dual"))
    }

    private fun export(licenseConfig: String, extraConfig: String = ""): Map<*, *> {
        writeProject(licenseConfig, extraConfig)
        runner().build()
        return JsonSlurper().parse(File(projectDir, "aboutlibraries.json")) as Map<*, *>
    }

    private fun writeProject(licenseConfig: String, extraConfig: String = "") {
        File(projectDir, "settings.gradle.kts").writeText("""rootProject.name = "test-project"""")
        File(projectDir, "build.gradle.kts").writeText(
            """
            plugins {
                id("java-library")
                id("com.mikepenz.aboutlibraries.plugin")
            }
            repositories { maven(url = "repo") }
            dependencies {
                implementation("com.example:dual:1.0")
                implementation("com.other:single:1.0")
            }
            aboutLibraries {
                offlineMode = true
                export {
                    outputFile = file("aboutlibraries.json")
                }
                license {
                    $licenseConfig
                }
                $extraConfig
            }
            """.trimIndent()
        )
    }

    @Suppress("WithPluginClasspathUsage")
    private fun runner(): GradleRunner = GradleRunner.create()
        .withProjectDir(projectDir)
        .withArguments("exportLibraryDefinitions", "--stacktrace")
        .withPluginClasspath()

    private fun Map<*, *>.licensesOf(uniqueId: String): Set<Any?> {
        val library = (this["libraries"] as List<*>).map { it as Map<*, *> }.firstOrNull { it["uniqueId"] == uniqueId }
        assertTrue(library != null, "$uniqueId missing in output")
        return (library!!["licenses"] as List<*>).toSet()
    }

    private fun Map<*, *>.licenseNamesOf(uniqueId: String): List<Any?> {
        val licenses = this["licenses"] as Map<*, *>
        return licensesOf(uniqueId).map { (licenses[it] as Map<*, *>)["name"] }
    }

    private fun Map<*, *>.licenseKeys(): Set<Any?> = (this["licenses"] as Map<*, *>).keys.toSet()

    private fun publishModule(group: String, artifact: String, vararg licenses: Pair<String, String>) {
        val dir = File(projectDir, "repo/${group.replace('.', '/')}/$artifact/1.0").apply { mkdirs() }
        File(dir, "$artifact-1.0.pom").writeText(
            """
            <project>
              <modelVersion>4.0.0</modelVersion>
              <groupId>$group</groupId>
              <artifactId>$artifact</artifactId>
              <version>1.0</version>
              <licenses>
                ${licenses.joinToString("") { (name, url) -> "<license><name>$name</name><url>$url</url></license>" }}
              </licenses>
            </project>
            """.trimIndent()
        )
        File(dir, "$artifact-1.0.jar").writeBytes(ByteArray(0))
    }

    private companion object {
        val APACHE = "Apache-2.0" to "https://spdx.org/licenses/Apache-2.0.html"
        val GPL = "GPL-2.0-only" to "https://spdx.org/licenses/GPL-2.0-only.html"
        val MIT = "MIT" to "https://spdx.org/licenses/MIT.html"
    }
}
