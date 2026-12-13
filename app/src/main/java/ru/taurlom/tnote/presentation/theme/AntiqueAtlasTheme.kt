package ru.taurlom.tnote.presentation.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Premium artwork is opt-in; regular themes never load these resources. */
internal val LocalAntiqueAtlas = staticCompositionLocalOf { false }

internal val AntiqueInk = Color(0xFF493018)
internal val AntiqueLine = Color(0xFF88623A)
internal val AntiqueCard = Color(0xFFF4DCB5)
private val AntiqueParchment = Color(0xFFF0D3A5)
private val Panel = Color(0xFFEAC899)
private val Ivory = Color(0xFFFFEDCD)
private val Wax = Color(0xFF853829)
private val AntiqueOchre = Color(0xFF73481F)
private val Selected = Color(0xFFDCB17A)

internal val AtlasTheme = AppThemeSpec(
    colorScheme = lightColorScheme(
        primary = Wax,
        onPrimary = Ivory,
        primaryContainer = Panel,
        onPrimaryContainer = AntiqueInk,
        secondary = AntiqueOchre,
        onSecondary = Ivory,
        secondaryContainer = Selected,
        onSecondaryContainer = AntiqueInk,
        tertiary = AntiqueOchre,
        onTertiary = Ivory,
        background = AntiqueParchment,
        onBackground = AntiqueInk,
        surface = Ivory,
        onSurface = AntiqueInk,
        surfaceVariant = AntiqueCard,
        onSurfaceVariant = AntiqueInk,
        surfaceContainer = AntiqueCard,
        surfaceContainerHigh = Panel,
        surfaceContainerHighest = Panel,
        outline = AntiqueLine,
    ),
    colors = AppColors(
        appBarContainer = Panel,
        appBarScrolledContainer = AntiqueParchment,
        appBarContent = AntiqueInk,
        dialogContainer = Ivory,
        dialogBorder = AntiqueLine,
        dialogTitle = AntiqueInk,
        dialogRadioContent = AntiqueInk,
        dialogContent = AntiqueInk,
        dialogContentMuted = AntiqueInk.copy(alpha = 0.78f),
        fieldContent = AntiqueInk,
        fieldBorder = Wax,
        fieldBorderUnfocused = AntiqueLine,
        fieldOnDarkContent = AntiqueInk,
        fieldOnDarkBorder = AntiqueLine,
        errorAccent = Wax,
        pickerBackdrop = AntiqueParchment,
        pickerDial = Panel,
        pickerDialContent = AntiqueInk,
        pickerSelector = Wax,
        pickerSelectorContent = Ivory,
        pickerChipSelectedContainer = Wax,
        pickerChipSelectedContent = Ivory,
        buttonContainer = Wax,
        buttonContent = Ivory,
        buttonDisabledContainer = Wax.copy(alpha = 0.42f),
        buttonDisabledContent = Ivory.copy(alpha = 0.72f),
        outlinedButtonContent = AntiqueInk,
        outlinedButtonBorder = AntiqueLine,
        chipSelectedContainer = Wax,
        chipSelectedContent = Ivory,
        chipContainer = Panel,
        chipContent = AntiqueInk,
        fabContainer = Wax,
        fabContent = Ivory,
        actionIcon = AntiqueOchre,
        menuItemContent = AntiqueInk,
        menuContainer = Ivory,
        menuBorder = Color.Transparent,
        snackbarContainer = AntiqueInk,
        snackbarContent = Ivory,
        snackbarAction = AntiqueParchment,
        bottomNavContainer = AntiqueCard,
        bottomNavIndicator = Selected,
        bottomNavActiveIcon = AntiqueInk,
        bottomNavInactiveIcon = AntiqueOchre,
        tabSelectedContent = AntiqueInk,
        tabContent = AntiqueOchre,
        tabIndicator = Wax,
        calendarCellContainer = AntiqueParchment,
        calendarWeekendContainer = Panel,
        calendarTodayContainer = Wax,
        calendarDayNumber = AntiqueInk,
        calendarTodayNumber = Ivory,
        calendarAdjacentDayNumber = AntiqueInk.copy(alpha = 0.56f),
        calendarHeader = AntiqueInk,
        calendarWeekdayLabel = AntiqueOchre,
        calendarEventMarker = AntiqueOchre,
        calendarNoteMarker = Wax,
        calendarPastMarker = AntiqueLine,
        sectionTitle = AntiqueOchre,
        storagePhotos = Color(0xFF586655),
        storageDocuments = Wax,
        storageDatabase = AntiqueOchre,
        storageOther = Color(0xFF526477),
        brandLogo = AntiqueInk,
        brandTitle = AntiqueInk,
        launchBackground = Ink,
    ),
    lightStatusBar = true,
)
