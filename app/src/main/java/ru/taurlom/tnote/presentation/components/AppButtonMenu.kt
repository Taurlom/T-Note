package ru.taurlom.tnote.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.taurlom.tnote.R
import ru.taurlom.tnote.presentation.theme.AppTheme

data class AppMenuAction(val title: String, @DrawableRes val iconRes: Int? = null, val enabled: Boolean = true, val onClick: () -> Unit)

/** Anchored overflow button with the same explicit theme roles on every screen. */
@Composable
fun AppButtonMenu(actions: List<AppMenuAction>, modifier: Modifier = Modifier, iconTint: Color = AppTheme.colors.actionIcon) {
    var expanded by remember { mutableStateOf(false) }
    val colors = AppTheme.colors
    Box(modifier) {
        IconButton(onClick = { expanded = true }, enabled = actions.isNotEmpty()) {
            Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more), tint = iconTint)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.menuContainer,
            border = BorderStroke(1.dp, colors.menuBorder),
        ) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.title) },
                    leadingIcon = action.iconRes?.let { icon -> { Icon(painterResource(icon), contentDescription = null) } },
                    enabled = action.enabled,
                    colors = MenuDefaults.itemColors(
                        textColor = colors.menuItemContent,
                        leadingIconColor = colors.menuItemContent,
                        trailingIconColor = colors.menuItemContent,
                        disabledTextColor = colors.menuItemContent.copy(alpha = 0.38f),
                        disabledLeadingIconColor = colors.menuItemContent.copy(alpha = 0.38f),
                        disabledTrailingIconColor = colors.menuItemContent.copy(alpha = 0.38f),
                    ),
                    onClick = {
                        expanded = false
                        action.onClick()
                    },
                )
            }
        }
    }
}
