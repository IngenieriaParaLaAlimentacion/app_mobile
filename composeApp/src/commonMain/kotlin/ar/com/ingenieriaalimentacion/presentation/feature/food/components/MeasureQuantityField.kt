package ar.com.ingenieriaalimentacion.presentation.feature.food.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ar.com.ingenieriaalimentacion.core.design_system.components.input.AlUnitInput
import ar.com.ingenieriaalimentacion.core.design_system.components.sheet.AlBottomSheet
import ar.com.ingenieriaalimentacion.core.design_system.theme.AlTheme
import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodMeasure
import ar.com.ingenieriaalimentacion.domain.model.food.FoodUnit
import ar.com.ingenieriaalimentacion.domain.model.food.baseMeasure
import ar.com.ingenieriaalimentacion.domain.util.BaseQuantityPreview
import ar.com.ingenieriaalimentacion.domain.util.previewBaseQuantity
import ar.com.ingenieriaalimentacion.presentation.common.formatQuantityWithUnit

/**
 * Quantity input of a food line typed in [measure]. When [measures] offers more than one option the
 * unit suffix opens a bottom sheet to pick another; a non-base measure shows the converted amount
 * ("≈ 0,6 kg") under the field while it has no error to show. Integer-only when [measure] is
 * `unidades`.
 */
@Composable
internal fun MeasureQuantityField(
    value: String,
    error: String?,
    measure: EntryMeasure,
    baseUnit: FoodUnit,
    measures: List<FoodMeasure>,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    onMeasureSelected: (EntryMeasure) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Cantidad",
    scrollState: ScrollState? = null,
    isImeVisible: Boolean = false,
) {
    var showPicker by remember { mutableStateOf(false) }
    val pickable = measures.size > 1
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.xs),
    ) {
        AlUnitInput(
            modifier = Modifier.fillMaxWidth(),
            value = value,
            onValueChange = onValueChange,
            onFocusChange = onFocusChange,
            unit = measure.shortLabel,
            error = error,
            enabled = enabled,
            integerOnly = measure == EntryMeasure.Unidades,
            label = label,
            scrollState = scrollState,
            isImeVisible = isImeVisible,
            onUnitClick = if (pickable) ({ showPicker = true }) else null,
            unitClickLabel = "Cambiar medida",
        )
        if (error == null) {
            previewLabel(value, measure, baseUnit, measures)?.let {
                Text(text = it, style = AlTheme.typography.caption, color = AlTheme.colors.textMuted)
            }
        }
    }
    if (showPicker) {
        MeasurePickerSheet(
            selected = measure,
            baseUnit = baseUnit,
            measures = measures,
            onSelect = {
                showPicker = false
                onMeasureSelected(it)
            },
            onDismiss = { showPicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MeasurePickerSheet(
    selected: EntryMeasure,
    baseUnit: FoodUnit,
    measures: List<FoodMeasure>,
    onSelect: (EntryMeasure) -> Unit,
    onDismiss: () -> Unit,
) {
    AlBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .selectableGroup(),
        ) {
            Text(
                text = "Medida",
                modifier = Modifier.padding(AlTheme.spacing.md),
                style = AlTheme.typography.subtitle,
                color = AlTheme.colors.textBase,
            )
            measures.forEach { option ->
                FoodSelectionOption(
                    title = optionTitle(option, baseUnit),
                    selected = option.measure == selected,
                    onClick = { onSelect(option.measure) },
                )
            }
        }
    }
}

/** "Unidades (u) · 1 ≈ 0,2 kg"; the base unit and sub-quantum factors show the label alone. */
private fun optionTitle(option: FoodMeasure, baseUnit: FoodUnit): String {
    val one = previewBaseQuantity("1", option.basePerMeasure, baseUnit)
    return if (option.measure != baseUnit.baseMeasure && one is BaseQuantityPreview.Converted) {
        "${option.measure.optionLabel} · 1 ≈ ${formatQuantityWithUnit(one.quantity, baseUnit)}"
    } else {
        option.measure.optionLabel
    }
}
