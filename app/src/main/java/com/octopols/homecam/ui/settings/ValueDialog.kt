package com.octopols.homecam.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.octopols.homecam.R
import com.octopols.homecam.ui.common.SecondaryButton
import com.octopols.homecam.ui.theme.CardShape
import com.octopols.homecam.ui.theme.ChipShape
import com.octopols.homecam.ui.theme.FocusTokens
import com.octopols.homecam.ui.theme.Spacing

/**
 * One value, edited in a modal.
 *
 * Editing in place is what made the recorder card unusable. An address stepper and a text field both want up
 * and down, and so does the list they sit in, so focus could enter the address and never leave — every press
 * of down decremented an octet instead of moving on. A modal holds a single field with nowhere else for the
 * d-pad to go, which removes that conflict rather than trying to arbitrate it.
 *
 * Down is routed to the buttons explicitly. A text field consumes the key first to move a cursor between
 * lines, so ordinary focus search never sees it and would strand the viewer on the field.
 */
@Composable
fun ValueDialog(
    title: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ValueKind = ValueKind.Text,
    isValid: (String) -> Boolean = String::isNotBlank,
) {
    Dialog(onDismissRequest = onDismiss) {
        var entry by remember { mutableStateOf(initial) }
        val field = remember { FocusRequester() }
        val confirm = remember { FocusRequester() }
        val cancel = remember { FocusRequester() }
        val valid = isValid(entry)

        Surface(
            modifier = modifier.width(DIALOG_WIDTH),
            shape = CardShape,
            tonalElevation = FocusTokens.Elevation2,
        ) {
            Column(
                modifier = Modifier.padding(Spacing.L),
                verticalArrangement = Arrangement.spacedBy(Spacing.M),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Box(
                    modifier = Modifier
                        .clip(ChipShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.S, vertical = Spacing.XS),
                ) {
                    BasicTextField(
                        value = entry,
                        onValueChange = { entry = kind.coerce(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = when (kind) {
                                // Decimal rather than Number: the dot has to be reachable for the addresses
                                // where auto-advance cannot guess the octet boundary.
                                ValueKind.Address -> KeyboardType.Decimal
                                ValueKind.Number -> KeyboardType.Number
                                ValueKind.Text -> KeyboardType.Text
                            },
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (valid) onConfirm(entry) },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(field)
                            .onPreviewKeyEvent { event ->
                                // Save refuses focus while the entry is invalid, so an empty address would
                                // otherwise leave the field with no way down to either button.
                                val down = event.key == Key.DirectionDown
                                if (event.type == KeyEventType.KeyDown && down) {
                                    runCatching { (if (valid) confirm else cancel).requestFocus() }.isSuccess
                                } else {
                                    false
                                }
                            },
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.S),
                ) {
                    SecondaryButton(
                        text = stringResource(R.string.action_save),
                        onClick = { onConfirm(entry) },
                        enabled = valid,
                        modifier = Modifier.focusRequester(confirm),
                    )
                    SecondaryButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = onDismiss,
                        modifier = Modifier.focusRequester(cancel),
                    )
                }
            }
        }

        LaunchedEffect(Unit) { runCatching { field.requestFocus() } }
    }
}

private val DIALOG_WIDTH = 520.dp
