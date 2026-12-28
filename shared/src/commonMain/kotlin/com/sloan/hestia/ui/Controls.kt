package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Something to press, or to hold when there is an [onHold], dark until it is [lit]. What's inside takes the colour that reads on it. */
@Composable
internal fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    lit: Boolean = false,
    shape: Shape = CircleShape,
    rest: Color = Hearth.Well,
    role: Role = Role.Button,
    label: String? = null,
    onHold: (() -> Unit)? = null,
    holdLabel: String? = null,
    content: @Composable () -> Unit,
) = Box(
    modifier
        .clip(shape)
        .then(if (lit) Modifier.background(Hearth.Ember) else Modifier.background(rest))
        .combinedClickable(role = role, onClickLabel = label, onLongClickLabel = holdLabel, onLongClick = onHold, onClick = onClick),
    Alignment.Center,
) { CompositionLocalProvider(LocalContentColor provides if (lit) Hearth.Ink else Hearth.Cream, content = content) }

@Composable
internal fun Glyph(icon: ImageVector, label: String?, size: Dp = 26.dp) = Icon(icon, label, Modifier.size(size), LocalContentColor.current)

@Composable
internal fun IconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier.size(56.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
    Alignment.Center,
) { Glyph(icon, label) }

/** A page's or a title's name. */
@Composable
internal fun Heading(text: String, size: TextUnit, modifier: Modifier = Modifier, maxLines: Int = 2) = Text(
    text,
    modifier.semantics { heading() },
    fontSize = size,
    lineHeight = size * 1.08f,
    letterSpacing = size * -0.01f,
    fontWeight = FontWeight.SemiBold,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

@Composable
internal fun Label(text: String, modifier: Modifier = Modifier, size: TextUnit = 17.sp, maxLines: Int = 1) = Text(
    text,
    modifier,
    fontSize = size,
    lineHeight = size * 1.25f,
    fontWeight = FontWeight.SemiBold,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

/** The smaller print beside or under a [Label]. */
@Composable
internal fun Detail(text: String, modifier: Modifier = Modifier, size: TextUnit = 16.sp, maxLines: Int = 1) = Text(
    text,
    modifier,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontSize = size,
    lineHeight = size * 1.25f,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

/** Words meant to be read, not glanced at. */
@Composable
internal fun StoryText(text: String, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE, align: TextAlign = TextAlign.Start) =
    Text(text, modifier, fontSize = 17.sp, lineHeight = 25.sp, textAlign = align, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

/** A round-ended button with words, [lit] when it is the one thing to press. */
@Composable
internal fun PillButton(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    lit: Boolean = true,
) = Pressable(onClick, modifier.height(56.dp), lit) {
    Row(Modifier.padding(horizontal = 22.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        icon?.let { Glyph(it, null, 22.dp) }
        Label(label, size = 18.sp)
    }
}

/** One choice in a row of them. */
@Composable
internal fun Chip(label: String, selected: Boolean, onClick: () -> Unit) = Box(
    Modifier
        .height(48.dp)
        .clip(CircleShape)
        .background(if (selected) Hearth.Highlight else Hearth.Well)
        .semantics { this.selected = selected }
        .clickable(role = Role.Tab, onClick = onClick)
        .padding(horizontal = 18.dp),
    Alignment.Center,
) { Text(label, color = if (selected) Hearth.Ink else Hearth.Cream, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }

@Composable
internal fun Message(text: String) = Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) { Label(text, size = 19.sp, maxLines = 3) }

@Composable
internal fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    leading: ImageVector? = null,
    onDone: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        textStyle = LocalTextStyle.current.copy(color = Hearth.Cream, fontSize = 17.sp, lineHeight = 21.sp),
        singleLine = true,
        cursorBrush = SolidColor(colors.primary),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions =
            if (secret) KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)
            else KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onDone = { onDone() }, onSearch = { focus.clearFocus() }),
        decorationBox = { field ->
            Row(
                Modifier.height(48.dp).clip(CircleShape).background(Hearth.Well).padding(horizontal = 18.dp),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterVertically,
            ) {
                leading?.let { Icon(it, null, Modifier.size(22.dp), colors.onSurfaceVariant) }
                Box(Modifier.weight(1f), Alignment.CenterStart) {
                    if (value.isEmpty()) Detail(label, size = 17.sp)
                    field()
                }
            }
        },
    )
}
