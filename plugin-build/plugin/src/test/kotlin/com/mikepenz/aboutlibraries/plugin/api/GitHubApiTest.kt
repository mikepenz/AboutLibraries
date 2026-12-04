package com.mikepenz.aboutlibraries.plugin.api

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class GitHubApiTest {

    /**
     * https://github.com/mikepenz/AboutLibraries/issues/1488 — maven appends module names to an
     * inherited scm url, which must not hide the repository itself from the license lookup.
     */
    @Test
    fun `module paths appended to the repository url do not hide the repository`() {
        assertEquals("qos-ch" to "slf4j", discoverBase("https://github.com/qos-ch/slf4j/slf4j-parent/slf4j-api"))
    }

    @Test
    fun `repository urls with trailing slash or git suffix are discovered`() {
        assertEquals("mikepenz" to "AboutLibraries", discoverBase("https://github.com/mikepenz/AboutLibraries"))
        assertEquals("mikepenz" to "AboutLibraries", discoverBase("https://github.com/mikepenz/AboutLibraries/"))
        assertEquals("mikepenz" to "AboutLibraries", discoverBase("https://github.com/mikepenz/AboutLibraries.git"))
        assertEquals("mikepenz" to "AboutLibraries", discoverBase("https://www.github.com/mikepenz/AboutLibraries"))
        assertEquals("qos-ch" to "slf4j", discoverBase("https://github.com/qos-ch/slf4j.git/slf4j-parent"))
    }

    @Test
    fun `maven scm prefixed repository urls are discovered`() {
        assertEquals("qos-ch" to "slf4j", discoverBase("scm:git:https://github.com/qos-ch/slf4j.git"))
        assertEquals("qos-ch" to "slf4j", discoverBase("scm:git:git://github.com/qos-ch/slf4j.git"))
    }

    @Test
    fun `incomplete malformed or non github urls are not discovered`() {
        // no repository name
        assertNull(discoverBase("https://github.com/mikepenz"))
        // the host is not github
        assertNull(discoverBase("https://gitlab.com/mikepenz/AboutLibraries"))
        // hosts that merely contain `github` are not github
        assertNull(discoverBase("https://notgithub.com/qos-ch/slf4j/module"))
        assertNull(discoverBase("https://github.example.com/qos-ch/slf4j"))
        // `github.com` in the path does not make it a github repository
        assertNull(discoverBase("https://example.com/github.com/mikepenz/AboutLibraries"))
        // the url is not parseable
        assertNull(discoverBase("not a url"))
    }

    @Test
    fun `encoded characters outside of github identifiers are rejected`() {
        // encoded quotes
        assertNull(discoverBase("https://github.com/mikepenz/AboutLibraries%22%2C%22operationName%22%3A%22x"))
        assertNull(discoverBase("https://github.com/mike%22penz/AboutLibraries"))
        // encoded backslashes
        assertNull(discoverBase("https://github.com/mikepenz/About%5CLibraries"))
        assertNull(discoverBase("https://github.com/mike%5Cpenz/AboutLibraries"))
        // encoded spaces
        assertNull(discoverBase("https://github.com/mikepenz/About%20Libraries"))
        // only the `.git` suffix as repository name
        assertNull(discoverBase("https://github.com/mikepenz/.git"))
    }
}
