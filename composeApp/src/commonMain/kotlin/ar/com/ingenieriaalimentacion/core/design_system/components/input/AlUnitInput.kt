package ar.com.ingenieriaalimentacion.core.design_system.components.input

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ar.com.ingenieriaalimentacion.core.design_system.theme.AlTheme
import ingenieria_alimentacion.composeapp.generated.resources.Res
import ingenieria_alimentacion.composeapp.generated.resources.ic_mingcute_down_line
import org.jetbrains.compose.resources.vectorResource

/**
 * Numeric field with a unit suffix rendered *inside* the field in the mono data face.
 *
 * Without [onUnitClick] the suffix is fixed, muted text (kg / L / unidades). With it, the suffix becomes a
 * tappable chip (accent text + down chevron) that opens the caller's measure
 * picker; [unitClickLabel] is its accessibility action label.
 *
 * [integerOnly] picks `KeyboardType.Number` (no decimal separator) over `Decimal`.
 *
 * Forwards [scrollState] / [isImeVisible] to [AlInput] so the IME scroll-into-view behavior works
 * unchanged for a dynamic list of these inside a scrolling form.
 */
@Composable
fun AlUnitInput(
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    error: String? = null,
    enabled: Boolean = true,
    integerOnly: Boolean = false,
    scrollState: ScrollState? = null,
    isImeVisible: Boolean = false,
    onFocusChange: (Boolean) -> Unit = {},
    onUnitClick: (() -> Unit)? = null,
    unitClickLabel: String? = null,
) {
    AlInput(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        error = error,
        enabled = enabled,
        keyboardOptions = if (integerOnly) IntegerKeyboard else DecimalKeyboard,
        trailingIcon = {
            if (onUnitClick == null) {
                Text(
                    text = unit,
                    style = AlTheme.typography.data,
                    color = AlTheme.colors.textMuted,
                )
            } else {
                val tint = if (enabled) AlTheme.colors.accent else AlTheme.colors.textMuted
                Row(
                    // No min height here: it would stretch the field past the standard 44 dp.
                    // Compose already widens a small clickable's touch area to 48 dp.
                    modifier = Modifier
                        .clickable(
                            enabled = enabled,
                            role = Role.Button,
                            onClickLabel = unitClickLabel,
                            onClick = onUnitClick,
                        )
                        .padding(horizontal = AlTheme.spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AlTheme.spacing.xs),
                ) {
                    Text(
                        text = unit,
                        style = AlTheme.typography.data,
                        color = tint,
                    )
                    Icon(
                        imageVector = vectorResource(Res.drawable.ic_mingcute_down_line),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        },
        scrollState = scrollState,
        isImeVisible = isImeVisible,
        onFocusChange = onFocusChange,
    )
}

private val IntegerKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
private val DecimalKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)
