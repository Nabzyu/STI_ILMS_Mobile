package com.example.stismartlib.ui.components

import com.composables.icons.lucide.*

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stismartlib.R
import com.example.stismartlib.ui.theme.AccentYellow35
import com.example.stismartlib.ui.theme.CardShadow
import com.example.stismartlib.ui.theme.EyebrowStyle
import com.example.stismartlib.ui.theme.StiBrandBlue
import com.example.stismartlib.ui.theme.StiMarkBlue
import com.example.stismartlib.ui.theme.StiYellow
import com.example.stismartlib.data.StatusTone
import com.example.stismartlib.data.resolveStatusTone
import com.example.stismartlib.data.statusBadgeLabel
import com.example.stismartlib.ui.theme.ErrorRed
import com.example.stismartlib.ui.theme.SuccessGreen
import com.example.stismartlib.ui.theme.ToneColors
import com.example.stismartlib.ui.theme.WarningAccent
import com.example.stismartlib.ui.theme.semanticColors
import com.example.stismartlib.ui.theme.webPalette

val ShapeXl = RoundedCornerShape(12.dp)
val Shape2Xl = RoundedCornerShape(16.dp)
val Shape3Xl = RoundedCornerShape(24.dp)
val ShapePill = RoundedCornerShape(999.dp)

@Composable
fun StiMarkTile(
    size: Dp = 40.dp,
    contentDescription: String? = "STI"
) {
    Image(
        painter = painterResource(R.drawable.ic_sti_logo),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(6.dp))
    )
}

@Composable
fun StiMark(onDark: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StiMarkTile()
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = stringResource(R.string.system_identity_line),
                color = if (onDark) Color.White else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
                letterSpacing = (-0.01).sp
            )
            Text(
                text = stringResource(R.string.system_full_descriptor),
                color = if (onDark) {
                    Color.White.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = FontWeight.SemiBold,
                fontSize = 8.sp,
                letterSpacing = 0.35.sp
            )
        }
    }
}

@Composable
fun PageHeader(
    eyebrow: String,
    title: String,
    description: String? = null,
    action: @Composable (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (eyebrow.isNotBlank()) {
            Text(
                text = eyebrow.uppercase(),
                style = EyebrowStyle,
                color = linkInk()
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.webPalette.headerText
        )
        if (description != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp
            )
        }
        if (action != null) {
            Spacer(modifier = Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(1.dp, Shape2Xl, spotColor = CardShadow, ambientColor = CardShadow)
            .clip(Shape2Xl)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, Shape2Xl)
            .padding(contentPadding)
    ) {
        content()
    }
}

/** ELMS-style section card alias */
@Composable
fun ElmsSectionCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) = SectionCard(modifier, contentPadding, content)

@Composable
fun StatCard(
    label: String,
    value: String,
    note: String? = null,
    icon: ImageVector,
    highlight: Boolean = false,
    modifier: Modifier = Modifier,
    tone: StatusTone? = null,
) {
    val colors = tone?.let { toneColors(it) }
    // The web draws a left accent for warning and error cards only.
    val accent = when (tone) {
        StatusTone.Warning -> WarningAccent
        StatusTone.Error -> ErrorRed
        else -> null
    }
    SectionCard(modifier = modifier, contentPadding = 0.dp) {
        Box {
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(16.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        label,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        value,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.webPalette.headerText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (note != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            note,
                            color = MaterialTheme.webPalette.mutedText,
                            fontSize = 11.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(ShapeXl)
                        .background(
                            when {
                                colors != null -> colors.soft
                                highlight -> AccentYellow35
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                        .padding(10.dp)
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = when {
                            colors != null -> colors.icon
                            highlight -> StiMarkBlue
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (accent != null) {
                Box(Modifier.matchParentSize()) {
                    Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
                }
            }
        }
    }
}

@Composable
private fun toneColors(tone: StatusTone): ToneColors {
    val semantic = MaterialTheme.semanticColors
    return when (tone) {
        StatusTone.Error -> semantic.error
        StatusTone.Warning -> semantic.warning
        StatusTone.Success -> semantic.success
        StatusTone.Info -> semantic.info
        StatusTone.Neutral -> semantic.neutral
    }
}

private fun toneIcon(tone: StatusTone): ImageVector = when (tone) {
    StatusTone.Error -> Lucide.CircleAlert
    StatusTone.Warning -> Lucide.Clock3
    StatusTone.Success -> Lucide.CircleCheck
    StatusTone.Info -> Lucide.Info
    StatusTone.Neutral -> Lucide.CircleMinus
}

@Composable
fun StatusBadge(label: String, tone: StatusTone = resolveStatusTone(label)) {
    val colors = toneColors(tone)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(ShapePill)
            .background(colors.soft)
            .border(1.dp, colors.ring, ShapePill)
            .padding(horizontal = 10.dp, vertical = 2.dp)
    ) {
        Icon(toneIcon(tone), contentDescription = null, tint = colors.ink, modifier = Modifier.size(13.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = statusBadgeLabel(label),
            color = colors.ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/** Old call shape: the web map wins; warning only colours a label the map does not know. */
@Composable
fun StatusBadge(label: String, warning: Boolean) {
    val mapped = resolveStatusTone(label)
    StatusBadge(label, if (mapped == StatusTone.Neutral && warning) StatusTone.Warning else mapped)
}

@Composable
fun ElmsPillTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    count: Int? = null,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) StiBrandBlue else Color.Transparent
    val fg = if (selected) Color.White else MaterialTheme.webPalette.headerText
    Row(
        modifier = modifier
            .sizeIn(minHeight = 48.dp)
            .clip(ShapePill)
            .background(bg)
            .then(
                if (!selected) Modifier.border(1.dp, MaterialTheme.webPalette.borderStrong, ShapePill)
                else Modifier
            )
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Tab
                contentDescription = if (count != null) "$label, $count" else label
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        if (count != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 22.dp, minHeight = 22.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else StiBrandBlue),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = count.toString(),
                    color = if (selected) StiBrandBlue else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
fun ElmsCountBadge(
    count: Int,
    modifier: Modifier = Modifier
) {
    if (count <= 0) return
    Box(
        modifier = modifier
            .sizeIn(minWidth = 16.dp, minHeight = 16.dp)
            .clip(ShapePill)
            .background(StiBrandBlue)
            .border(1.5.dp, MaterialTheme.colorScheme.surface, ShapePill)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = TextStyle(
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun ElmsListRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    leading: @Composable () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    subtitleMaxLines: Int = 1,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 64.dp)
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(ShapeXl)
                        .clickable(onClick = onClick)
                        .semantics {
                            role = Role.Button
                            contentDescription = title
                        }
                } else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(ShapeXl)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            leading()
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = subtitleMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

enum class ElmsBannerTone { Error, Success, Info, Warning }

@Composable
fun ElmsBanner(
    message: String,
    tone: ElmsBannerTone = ElmsBannerTone.Error,
    modifier: Modifier = Modifier,
    title: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val semantic = MaterialTheme.semanticColors
    // Web NoticeBanner: error and success are solid fills with white text; warning and info are soft fills.
    val bg: Color
    val border: Color
    val fg: Color
    when (tone) {
        ElmsBannerTone.Error -> {
            bg = ErrorRed; border = bg; fg = Color.White
        }
        ElmsBannerTone.Success -> {
            bg = SuccessGreen; border = bg; fg = Color.White
        }
        ElmsBannerTone.Warning -> {
            val warning = MaterialTheme.semanticColors.warning
            bg = warning.soft; border = warning.ring; fg = warning.ink
        }
        ElmsBannerTone.Info -> {
            bg = semantic.info.soft; border = semantic.info.ring; fg = MaterialTheme.webPalette.headerText
        }
    }
    val icon = when (tone) {
        ElmsBannerTone.Error -> Lucide.CircleAlert
        ElmsBannerTone.Success -> Lucide.CircleCheck
        ElmsBannerTone.Warning -> Lucide.TriangleAlert
        ElmsBannerTone.Info -> Lucide.Info
    }
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .clip(ShapeXl)
            .background(bg)
            .border(1.dp, border, ShapeXl)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = message,
                color = fg,
                fontSize = 13.sp,
                fontWeight = if (title.isNullOrBlank()) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel, color = fg, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun ElmsEmptyState(
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector = Lucide.Inbox,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(ShapeXl)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.webPalette.mutedText, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.webPalette.headerText,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        if (description.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            PortalButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun ElmsLoadingBlock(modifier: Modifier = Modifier, label: String? = null) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            color = linkInk(),
            modifier = Modifier.size(36.dp),
            strokeWidth = 3.dp
        )
        if (label != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

enum class PortalButtonVariant { Primary, Secondary, Ghost, Yellow }

@Composable
fun PortalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PortalButtonVariant = PortalButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val palette = MaterialTheme.webPalette
    val background = when (variant) {
        PortalButtonVariant.Primary -> StiBrandBlue
        PortalButtonVariant.Secondary -> palette.secondaryButtonBg
        PortalButtonVariant.Ghost -> Color.Transparent
        PortalButtonVariant.Yellow -> StiYellow
    }
    val contentColor = when (variant) {
        PortalButtonVariant.Primary -> Color.White
        PortalButtonVariant.Yellow -> palette.accentInk
        PortalButtonVariant.Secondary -> palette.headerText
        PortalButtonVariant.Ghost -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when (variant) {
        PortalButtonVariant.Secondary -> palette.borderStrong
        else -> Color.Transparent
    }
    val clickable = enabled && !loading

    Row(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 52.dp)
            .clip(ShapeXl)
            .background(if (clickable) background else background.copy(alpha = 0.45f))
            .border(1.dp, borderColor, ShapeXl)
            .clickable(enabled = clickable, onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = text
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = contentColor,
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
        } else if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text, color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun PortalField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    textFieldModifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: @Composable (() -> Unit)? = null,
    trailingIcon: ImageVector? = null,
    error: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    val palette = MaterialTheme.webPalette
    val errorTone = MaterialTheme.semanticColors.error
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor = when {
        error != null -> MaterialTheme.colorScheme.error
        !enabled -> MaterialTheme.colorScheme.outline
        focused -> palette.focusBorder
        else -> palette.borderStrong
    }
    val fieldBg = when {
        !enabled -> palette.bgMuted
        error != null -> errorTone.soft
        else -> MaterialTheme.colorScheme.surface
    }
    val contentAlpha = if (enabled) 1f else 0.55f

    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotEmpty()) {
            Text(
                label,
                color = palette.headerText.copy(alpha = contentAlpha),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 52.dp)
                .clip(ShapeXl)
                .border(if (focused) 1.5.dp else 1.dp, borderColor, ShapeXl)
                .background(fieldBg)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                leadingIcon,
                contentDescription = null,
                tint = palette.mutedText.copy(alpha = contentAlpha),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        color = palette.mutedText.copy(alpha = contentAlpha),
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    minLines = minLines,
                    enabled = enabled,
                    readOnly = readOnly,
                    interactionSource = interaction,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    cursorBrush = SolidColor(palette.focusBorder),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(textFieldModifier),
                )
            }
            if (trailing != null || trailingIcon != null) {
                Box(
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (trailing != null) {
                        trailing()
                    } else if (trailingIcon != null) {
                        Icon(
                            trailingIcon,
                            contentDescription = null,
                            tint = palette.mutedText.copy(alpha = contentAlpha),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        if (error != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                error,
                color = errorTone.ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Web link and eyebrow ink: #0b5ea2 in light mode, #93c5fd in dark mode (ui.tsx). */
@Composable
fun linkInk(): Color = MaterialTheme.webPalette.linkInk
