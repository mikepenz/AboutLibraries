package com.mikepenz.aboutlibraries.ui.compose.m3

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.ui.compose.ChipColors
import com.mikepenz.aboutlibraries.ui.compose.DefaultChipColors
import com.mikepenz.aboutlibraries.ui.compose.DefaultLibraryColors
import com.mikepenz.aboutlibraries.ui.compose.LibraryColors
import com.mikepenz.aboutlibraries.ui.compose.LibraryDefaults
import com.mikepenz.aboutlibraries.ui.compose.m3.sheet.LibraryDetailSheet
import com.mikepenz.aboutlibraries.ui.compose.m3.style.m3VariantColors
import com.mikepenz.aboutlibraries.ui.compose.m3.style.m3VariantTextStyles
import com.mikepenz.aboutlibraries.ui.compose.style.DefaultLibraryActionBadges
import com.mikepenz.aboutlibraries.ui.compose.style.LibrariesStyle
import com.mikepenz.aboutlibraries.ui.compose.style.LibraryActionBadges
import com.mikepenz.aboutlibraries.ui.compose.style.VariantColors
import com.mikepenz.aboutlibraries.ui.compose.style.VariantTextStyles
import com.mikepenz.aboutlibraries.ui.compose.style.defaultVariantDimensions
import com.mikepenz.aboutlibraries.ui.compose.style.defaultVariantPadding
import com.mikepenz.aboutlibraries.ui.compose.style.defaultVariantShapes
import com.mikepenz.aboutlibraries.ui.compose.style.librariesStyle
import com.mikepenz.aboutlibraries.ui.compose.util.strippedLicenseContent
import com.mikepenz.aboutlibraries.ui.compose.variant.DefaultLibraryBadges
import com.mikepenz.aboutlibraries.ui.compose.variant.Libraries
import com.mikepenz.aboutlibraries.ui.compose.variant.LibrariesDensity
import com.mikepenz.aboutlibraries.ui.compose.variant.LibrariesVariant
import com.mikepenz.aboutlibraries.ui.compose.variant.LibraryActionKind
import com.mikepenz.aboutlibraries.ui.compose.variant.LibraryActionMode
import com.mikepenz.aboutlibraries.ui.compose.variant.LibraryBadges
import com.mikepenz.aboutlibraries.ui.compose.variant.LibraryDetailMode

/**
 * Stateful overload — owns dialog/sheet state internally.
 *
 * Displays all provided libraries in a list using the Material 3 theme.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LibrariesContainer(
    libraries: Libs?,
    modifier: Modifier = Modifier,
    lazyListState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    badges: LibraryBadges = DefaultLibraryBadges,
    actionLabels: LibraryActionBadges = DefaultLibraryActionBadges,
    colors: LibraryColors = LibraryDefaults.libraryColors(),
    variant: LibrariesVariant = LibrariesVariant.Traditional,
    density: LibrariesDensity = LibrariesDensity.Cozy,
    detailMode: LibraryDetailMode = LibraryDetailMode.Inline,
    actionMode: LibraryActionMode = LibraryActionMode.Chips,
    variantColors: VariantColors = LibraryDefaults.m3VariantColors(),
    variantTextStyles: VariantTextStyles = LibraryDefaults.m3VariantTextStyles(),
    onLibraryClick: ((Library) -> Boolean)? = null,
    onActionClick: ((Library, LibraryActionKind) -> Boolean)? = null,
    header: (LazyListScope.() -> Unit)? = null,
    divider: (@Composable LazyItemScope.() -> Unit)? = null,
    footer: (LazyListScope.() -> Unit)? = null,
    libraryRow: (@Composable LazyItemScope.(index: Int, library: Library, expanded: Boolean, toggle: () -> Unit, style: LibrariesStyle) -> Unit)? = null,
    licenseDialogBody: (@Composable (Library, Modifier) -> Unit)? = { library, mod -> LicenseDialogBody(library = library, colors = colors, modifier = mod) },
    licenseDialogConfirmText: String = "OK",
    overscrollEffect: OverscrollEffect? = rememberOverscrollEffect(),
) {
    var openDialog by remember { mutableStateOf<Library?>(null) }
    var openSheet by remember { mutableStateOf<Library?>(null) }

    LibrariesContainer(
        libraries = libraries,
        dialogLibrary = openDialog,
        sheetLibrary = openSheet,
        onDialogLibraryChange = { openDialog = it },
        onSheetLibraryChange = { openSheet = it },
        modifier = modifier,
        lazyListState = lazyListState,
        overscrollEffect = overscrollEffect,
        contentPadding = contentPadding,
        badges = badges,
        actionLabels = actionLabels,
        colors = colors,
        variant = variant,
        density = density,
        detailMode = detailMode,
        actionMode = actionMode,
        variantColors = variantColors,
        variantTextStyles = variantTextStyles,
        onLibraryClick = onLibraryClick,
        onActionClick = onActionClick,
        header = header,
        divider = divider,
        footer = footer,
        libraryRow = libraryRow,
        licenseDialogBody = licenseDialogBody,
        licenseDialogConfirmText = licenseDialogConfirmText,
    )
}

/**
 * Stateless overload — caller owns [dialogLibrary] and [sheetLibrary] state.
 *
 * Use this overload to drive the dialog/sheet from outside (e.g. deep-link navigation, testing).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LibrariesContainer(
    libraries: Libs?,
    dialogLibrary: Library?,
    sheetLibrary: Library?,
    onDialogLibraryChange: (Library?) -> Unit,
    onSheetLibraryChange: (Library?) -> Unit,
    modifier: Modifier = Modifier,
    lazyListState: LazyListState = rememberLazyListState(),
    sheetState: SheetState? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    badges: LibraryBadges = DefaultLibraryBadges,
    actionLabels: LibraryActionBadges = DefaultLibraryActionBadges,
    colors: LibraryColors = LibraryDefaults.libraryColors(),
    variant: LibrariesVariant = LibrariesVariant.Traditional,
    density: LibrariesDensity = LibrariesDensity.Cozy,
    detailMode: LibraryDetailMode = LibraryDetailMode.Inline,
    actionMode: LibraryActionMode = LibraryActionMode.Chips,
    variantColors: VariantColors = LibraryDefaults.m3VariantColors(),
    variantTextStyles: VariantTextStyles = LibraryDefaults.m3VariantTextStyles(),
    onLibraryClick: ((Library) -> Boolean)? = null,
    onActionClick: ((Library, LibraryActionKind) -> Boolean)? = null,
    header: (LazyListScope.() -> Unit)? = null,
    divider: (@Composable LazyItemScope.() -> Unit)? = null,
    footer: (LazyListScope.() -> Unit)? = null,
    libraryRow: (@Composable LazyItemScope.(index: Int, library: Library, expanded: Boolean, toggle: () -> Unit, style: LibrariesStyle) -> Unit)? = null,
    licenseDialogBody: (@Composable (Library, Modifier) -> Unit)? = { library, mod -> LicenseDialogBody(library = library, colors = colors, modifier = mod) },
    licenseDialogConfirmText: String = "OK",
    overscrollEffect: OverscrollEffect? = rememberOverscrollEffect(),
) {
    val libs = libraries?.libraries.orEmpty()

    val variantPadding = remember(variant) {
        when (variant) {
            LibrariesVariant.Traditional -> LibraryDefaults.defaultVariantPadding()
            LibrariesVariant.Refined -> LibraryDefaults.defaultVariantPadding(
                rowPaddingCozy = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                rowPaddingCompact = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                rowHorizontal = 16.dp,
            )
        }
    }
    val variantDimensions = remember(variant) {
        LibraryDefaults.defaultVariantDimensions(
            headerIconSize = if (variant == LibrariesVariant.Refined) 32.dp else 48.dp,
            searchHeight = if (variant == LibrariesVariant.Refined) 34.dp else 44.dp,
        )
    }
    val variantShapes = remember(variant) {
        when (variant) {
            LibrariesVariant.Traditional -> LibraryDefaults.defaultVariantShapes()
            LibrariesVariant.Refined -> LibraryDefaults.defaultVariantShapes(
                headerSearchShape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
            )
        }
    }
    val style: LibrariesStyle = LibraryDefaults.librariesStyle(
        colors = variantColors,
        padding = variantPadding,
        dimensions = variantDimensions,
        textStyles = variantTextStyles,
        shapes = variantShapes,
    )

    val wrappedOnLibraryClick = remember(onLibraryClick) { onLibraryClick }
    val onSheetRequest = remember(onSheetLibraryChange) { { lib: Library -> onSheetLibraryChange(lib) } }
    val onDialogRequest = remember(onDialogLibraryChange) { { lib: Library -> onDialogLibraryChange(lib) } }

    Libraries(
        libraries = libs,
        style = style,
        modifier = modifier.background(colors.libraryBackgroundColor),
        variant = variant,
        density = density,
        detailMode = detailMode,
        actionMode = actionMode,
        badges = badges,
        actionLabels = actionLabels,
        contentPadding = contentPadding,
        state = lazyListState,
        overscrollEffect = overscrollEffect,
        header = header,
        divider = divider,
        footer = footer,
        libraryRow = libraryRow,
        onActionClick = onActionClick,
        onLibraryClick = wrappedOnLibraryClick,
        onSheetRequest = onSheetRequest,
        onDialogRequest = onDialogRequest,
    )

    if (dialogLibrary != null && licenseDialogBody != null) {
        LicenseDialog(
            library = dialogLibrary,
            style = style,
            colors = colors,
            confirmText = licenseDialogConfirmText,
            body = licenseDialogBody,
            onDismiss = { onDialogLibraryChange(null) },
        )
    }

    if (sheetLibrary != null) {
        LibraryDetailSheet(
            library = sheetLibrary,
            onDismiss = { onSheetLibraryChange(null) },
            style = style,
            actionMode = actionMode,
            actionLabels = actionLabels,
            sheetState = sheetState ?: rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
            onActionClick = onActionClick,
        )
    }
}

@Composable
fun LicenseDialog(
    library: Library,
    style: LibrariesStyle,
    colors: LibraryColors = LibraryDefaults.libraryColors(),
    confirmText: String = "OK",
    body: @Composable (Library, Modifier) -> Unit,
    onDismiss: () -> Unit,
) {
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        // Opt out of the platform default width so the dialog isn't pinned to a narrow centered
        // column; cap the width and use a smaller horizontal margin instead.
        properties = DialogProperties(usePlatformDefaultWidth = false),
        content = {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors.dialogBackgroundColor,
                contentColor = colors.dialogContentColor,
                // widthIn before fillMaxWidth: cap the width first, then fill up to the cap. The
                // reverse order fills to the incoming max (the full window on desktop, where the
                // dialog gets the whole window as its width constraint) and the cap has no effect.
                modifier = Modifier.widthIn(max = style.dimensions.licenseDialogMaxWidth).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column {
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .indication(interactionSource, LocalIndication.current)
                            .focusable(interactionSource = interactionSource)
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                    ) {
                        body(library, Modifier.padding(style.padding.licenseDialogContentPadding))
                    }
                    TextButton(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        onClick = onDismiss,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = colors.dialogConfirmButtonColor,
                        )
                    ) {
                        Text(confirmText)
                    }
                }
            }
        },
    )
}


@Composable
expect fun LicenseDialogBody(library: Library, colors: LibraryColors, modifier: Modifier = Modifier)

@Composable
internal fun DefaultLicenseDialogBody(library: Library, colors: LibraryColors, modifier: Modifier = Modifier) {
    val license = remember(library) { library.strippedLicenseContent.takeIf { it.isNotEmpty() } }
    if (license != null) {
        Text(
            text = license,
            modifier = modifier,
            color = colors.dialogContentColor
        )
    }
}

/**
 * Creates a [LibraryColors] that represents the default colors used in a [Library].
 *
 * @param libraryBackgroundColor the background color of this [Library]
 * @param libraryContentColor the content color of this [Library]
 * @param versionChipColors the colors used for the version chip
 * @param licenseChipColors the colors used for the license chip
 * @param fundingChipColors the colors used for the funding chip
 * @param dialogBackgroundColor the dialog's background color of this [Library]
 * @param dialogContentColor the dialog's content color of this [Library]
 * @param dialogConfirmButtonColor the dialog's confirm button color of this [Library]
 */
@Composable
fun LibraryDefaults.libraryColors(
    libraryBackgroundColor: Color = MaterialTheme.colorScheme.background,
    libraryContentColor: Color = contentColorFor(libraryBackgroundColor),
    versionChipColors: ChipColors = chipColors(containerColor = libraryBackgroundColor),
    licenseChipColors: ChipColors = chipColors(),
    fundingChipColors: ChipColors = chipColors(
        containerColor = MaterialTheme.colorScheme.secondary,
        contentColor = contentColorFor(MaterialTheme.colorScheme.secondary),
    ),
    dialogBackgroundColor: Color = libraryBackgroundColor,
    dialogContentColor: Color = contentColorFor(dialogBackgroundColor),
    dialogConfirmButtonColor: Color = MaterialTheme.colorScheme.primary,
): LibraryColors = DefaultLibraryColors(
    libraryBackgroundColor = libraryBackgroundColor,
    libraryContentColor = libraryContentColor,
    versionChipColors = versionChipColors,
    licenseChipColors = licenseChipColors,
    fundingChipColors = fundingChipColors,
    dialogBackgroundColor = dialogBackgroundColor,
    dialogContentColor = dialogContentColor,
    dialogConfirmButtonColor = dialogConfirmButtonColor,
)

/**
 * Creates a [ChipColors] that represents the colors to use for a chip.
 */
@Composable
fun LibraryDefaults.chipColors(
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = contentColorFor(containerColor),
): ChipColors = DefaultChipColors(
    containerColor = containerColor,
    contentColor = contentColor,
)
