package app.kompakt.desk.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.switcher.SwitchMMD
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed

/** The one grey: a quieter second readout beside the main one. */
val Grey = Color(0xFF8A8A8A)

/** A labelled text box, Mudita style: the label small and bold, the words 22 sp, a dotted line under it. */
@Composable
fun InputField(value: String, onValueChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, label: String? = null,
               keyboard: KeyboardType = KeyboardType.Text, caps: KeyboardCapitalization = KeyboardCapitalization.Sentences,
               singleLine: Boolean = true, minHeight: Dp = 0.dp, focus: FocusRequester? = null, ime: ImeAction? = null,
               onDone: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = Space.Margin)) {
        if (label != null) TextMMD(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, fontSize = 17.sp,
            modifier = Modifier.padding(top = 10.dp))
        Box(Modifier.fillMaxWidth().heightIn(min = minHeight).padding(top = 6.dp, bottom = 8.dp)) {
            if (value.isEmpty()) TextMMD(hint, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label, color = Grey)
            BasicTextField(value, onValueChange, singleLine = singleLine,
                textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = Type.Label, color = Color.Black),
                cursorBrush = SolidColor(Color.Black),
                keyboardOptions = KeyboardOptions(capitalization = caps, keyboardType = keyboard, autoCorrectEnabled = keyboard == KeyboardType.Text,
                    imeAction = ime ?: if (singleLine) ImeAction.Next else ImeAction.Default),
                keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }, onSend = { onDone?.invoke() }, onGo = { onDone?.invoke() }),
                modifier = Modifier.fillMaxWidth().then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
                    .semantics { if (label != null) contentDescription = label })
        }
        Dotted()
    }
}

/**
 * A word in a box at the top right ("Save"); [filled] for the screen's one commit. While it can't be used it keeps its
 * place and its black word, outlined in dots (Mudita's way, never grey or faded), and fills once it can.
 */
@Composable
fun TopButton(label: String, filled: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    Box(Modifier.heightIn(min = 48.dp).padding(end = 4.dp)
        .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Box(Modifier.height(36.dp).then(if (filled && enabled) Modifier.background(Color.Black, shape) else Modifier.outline(enabled, 2.25.dp, shape))
            .padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            TextMMD(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontSize = Type.Button, maxLines = 1,
                color = if (filled && enabled) Color.White else Color.Black)
        }
    }
}

/**
 * One choice, as Mudita's System Language list measures on the phone: a 35 px circle with a 3 px ring and a 19 px dot,
 * its left edge on the 16 dp margin; the label at 80 px; the dotted line from 76 px. The row is the control, so a
 * screen reader says the label and whether it's chosen. A long label wraps and the row grows with it.
 */
@Composable
fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = Space.Row)
        .selectable(selected, remember { MutableInteractionSource() }, indication = null, role = Role.RadioButton, onClick = onClick)
        .padding(end = Space.Margin), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(60.dp).padding(start = Space.Margin), contentAlignment = Alignment.CenterStart) { RadioCircle(selected) }
        TextMMD(label, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f).padding(vertical = 10.dp))
    }
    RowDivider(start = 57.dp)
}

/** Mudita's radio circle, drawn: MMD's own comes out smaller than Mudita's lists use. */
@Composable
fun RadioCircle(selected: Boolean) {
    androidx.compose.foundation.Canvas(Modifier.size(26.dp)) {
        val ring = 2.25.dp.toPx()
        drawCircle(Color.Black, radius = (size.minDimension - ring) / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(ring))
        if (selected) drawCircle(Color.Black, radius = 7.dp.toPx())
    }
}

/**
 * A choice with a second line, its circle in the icon column as [RadioRow]'s: "1201 Broadway" over
 * "0.5 mi · Denver, CO 37203".
 */
@Composable
fun ChoiceRow(title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = Space.Row)
        .selectable(selected, remember { MutableInteractionSource() }, indication = null, role = Role.RadioButton, onClick = onClick)
        .padding(end = Space.Margin), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(60.dp).padding(start = Space.Margin), contentAlignment = Alignment.CenterStart) { RadioCircle(selected) }
        Column(Modifier.weight(1f).padding(top = 12.dp, bottom = 12.dp)) {
            // Two lines, so a long street ("524 Boulder Pike") is read whole.
            TextMMD(title, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) TextMMD(subtitle, style = MaterialTheme.typography.bodyLarge, fontSize = Type.Small, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
    RowDivider(start = 57.dp)
}

/** A quiet line ("work@example.com", "Includes their message"). */
@Composable
fun Quiet(text: String, modifier: Modifier = Modifier, center: Boolean = false) {
    TextMMD(text, style = MaterialTheme.typography.bodyLarge, fontSize = Type.Small, color = Grey, textAlign = if (center) TextAlign.Center else TextAlign.Start,
        modifier = modifier.fillMaxWidth().padding(start = Space.Margin, end = Space.Margin, top = 12.dp, bottom = 10.dp))
}



/**
 * A setting that's on or off, with Mudita's switch; the whole row flips it, and a screen reader says the label and
 * on or off once. One line (no [subtitle]) it's Mudita's 64 dp Settings row.
 */
@Composable
fun SwitchRow(label: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = if (subtitle == null) Space.Row else 74.dp)
        .toggleable(checked, remember { MutableInteractionSource() }, indication = null, role = Role.Switch) { onChange(it) }
        .padding(start = Space.Margin, end = Space.Margin), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            TextMMD(label, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label,
                fontWeight = if (subtitle != null) FontWeight.Bold else FontWeight.Normal)
            if (subtitle != null) TextMMD(subtitle, style = MaterialTheme.typography.bodyLarge, fontSize = Type.Small, maxLines = 2,
                modifier = Modifier.padding(top = 2.dp))
        }
        SwitchMMD(checked = checked, onCheckedChange = null)
    }
    RowDivider()
}
