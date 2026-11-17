package com.willone.willdesign.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.willone.willdesign.core.designsystem.WdColors
import com.willone.willdesign.core.designsystem.WdType

/** Category filter chip (selected = dark taupe with white text). */
@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bg by animateColorAsState(if (selected) WdColors.ChipSelected else WdColors.SecondaryContainer, label = "chipBg")
    val fg by animateColorAsState(if (selected) Color.White else WdColors.OnSecondaryContainer, label = "chipFg")
    Text(
        text = text,
        style = if (selected) WdType.Label else WdType.LabelMedium,
        color = fg,
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .semantics {
                this.selected = selected
                role = Role.Tab
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

/** Small overlay pill used on photos (category badge, "Tap to View 3D"). */
@Composable
fun PhotoPill(
    text: String,
    background: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = WdType.CaptionBold, color = Color.White)
    }
}

/** Tonal pill button, e.g. "Explore Details". */
@Composable
fun TonalPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: ImageVector? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(CircleShape)
            .background(WdColors.SecondaryContainer)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(text, style = WdType.CaptionBold.copy(fontSize = WdType.Label.fontSize), color = WdColors.OnSecondaryContainer)
        if (trailing != null) {
            Spacer(Modifier.width(4.dp))
            Icon(trailing, contentDescription = null, tint = WdColors.OnSecondaryContainer, modifier = Modifier.size(14.dp))
        }
    }
}

/** Full-width filled taupe button (Download 3D Model, View in 3D, Retry). */
@Composable
fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    container: Color = WdColors.Primary,
) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(if (enabled) container else container.copy(alpha = 0.5f))
            .semantics { role = Role.Button }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = WdType.Label.copy(fontSize = WdType.Body.fontSize), color = Color.White)
    }
}
