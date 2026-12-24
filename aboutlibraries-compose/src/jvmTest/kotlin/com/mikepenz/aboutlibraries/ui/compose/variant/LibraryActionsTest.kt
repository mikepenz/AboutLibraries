package com.mikepenz.aboutlibraries.ui.compose.variant

import androidx.compose.ui.platform.UriHandler
import com.mikepenz.aboutlibraries.entity.Library
import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryActionsTest {
    private val library = Library(
        uniqueId = "com.example:library",
        artifactVersion = "1.0.0",
        name = "Library",
        description = null,
        website = URL,
        developers = emptyList(),
        organization = null,
        scm = null,
    )
    private val openedUrls = mutableListOf<String>()
    private val licenseRequests = mutableListOf<Library>()

    private val browser = object : UriHandler {
        override fun openUri(uri: String) {
            openedUrls += uri
        }
    }

    /** Behaves like the handler of Compose on an Android device without a browser. */
    private val noBrowser = object : UriHandler {
        override fun openUri(uri: String) = throw IllegalArgumentException("Can't open $uri.")
    }

    private fun dispatch(kind: LibraryActionKind, url: String?, uriHandler: UriHandler, consume: Boolean = false) =
        dispatchAction(library, kind, url, { _, _ -> consume }, { licenseRequests += it }, uriHandler)

    @Test
    fun opensUrl() {
        dispatch(LibraryActionKind.License, URL, browser)
        assertEquals(listOf(URL), openedUrls)
        assertEquals(emptyList(), licenseRequests)
    }

    @Test
    fun ignoresUrlThatCannotBeOpened() {
        dispatch(LibraryActionKind.Website, URL, noBrowser)
        assertEquals(emptyList(), licenseRequests)
    }

    @Test
    fun showsLicenseContentIfUrlCannotBeOpened() {
        dispatch(LibraryActionKind.License, URL, noBrowser)
        assertEquals(listOf(library), licenseRequests)
    }

    @Test
    fun showsLicenseContentWithoutUrl() {
        dispatch(LibraryActionKind.License, null, browser)
        assertEquals(listOf(library), licenseRequests)
    }

    @Test
    fun consumedActionDoesNothing() {
        dispatch(LibraryActionKind.License, URL, browser, consume = true)
        assertEquals(emptyList(), openedUrls)
        assertEquals(emptyList(), licenseRequests)
    }

    private companion object {
        const val URL = "https://example.com"
    }
}
