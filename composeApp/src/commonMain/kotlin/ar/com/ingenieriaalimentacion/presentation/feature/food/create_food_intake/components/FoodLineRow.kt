package ar.com.ingenieriaalimentacion.presentation.feature.food.create_food_intake.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ar.com.ingenieriaalimentacion.core.design_system.components.button.AlIconButton
import ar.com.ingenieriaalimentacion.core.design_system.theme.AlTheme
import ar.com.ingenieriaalimentacion.domain.model.food.EntryMeasure
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.MeasureQuantityField
import ar.com.ingenieriaalimentacion.presentation.feature.food.create_food_intake.FoodIntakeLine
import ingenieria_alimentacion.composeapp.generated.resources.Res
import ingenieria_alimentacion.composeapp.generated.resources.ic_mingcute_delete

/**
 * Feature-local rather than a design-system component — it encodes *this* form's rules (the
 * measure defaults to the food's base unit and may be switched to any measure the catalog
 * advertises; the quantity is integer-only for the `unidades` measure), not a general shape.
 * Removal is immediate, with no confirm dialog: re-adding the food costs two taps.
 */
@Composable
fun FoodLineRow(
    line: FoodIntakeLine,
    enabled: Boolean,
    scrollState: ScrollState,
    isImeVisible: Boolean,
    onQuantityChange: (String) -> Unit,
    onQuantityFocusChange: (Boolean) -> Unit,
    onMeasureSelected: (EntryMeasure) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AlTheme.spacing.sm),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.xs),
            ) {
                Text(
                    text = line.food.name,
                    style = AlTheme.typography.bodyStrong,
                    color = AlTheme.colors.textBase,
                )
                Text(
                    text = line.food.categoryName,
                    style = AlTheme.typography.caption,
                    color = AlTheme.colors.textMuted,
                )
            }

            AlIconButton(
                icon = Res.drawable.ic_mingcute_delete,
                modifier = Modifier.size(48.dp),
                contentDescription = "Quitar ${line.food.name}",
                onClick = onRemove,
                tint = AlTheme.colors.textMuted,
                enabled = enabled,
            )
        }

        MeasureQuantityField(
            value = line.quantity.value,
            error = line.quantity.displayError,
            measure = line.measure,
            baseUnit = line.food.unit,
            measures = line.food.measures,
            enabled = enabled,
            onValueChange = onQuantityChange,
            onFocusChange = onQuantityFocusChange,
            onMeasureSelected = onMeasureSelected,
            scrollState = scrollState,
            isImeVisible = isImeVisible,
        )
    }
}
