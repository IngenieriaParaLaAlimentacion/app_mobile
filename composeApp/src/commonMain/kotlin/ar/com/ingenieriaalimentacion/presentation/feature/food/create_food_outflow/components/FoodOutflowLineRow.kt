package ar.com.ingenieriaalimentacion.presentation.feature.food.create_food_outflow.components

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
import ar.com.ingenieriaalimentacion.presentation.common.formatQuantityWithUnit
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.MeasureQuantityField
import ar.com.ingenieriaalimentacion.presentation.feature.food.create_food_outflow.FoodOutflowLine
import ingenieria_alimentacion.composeapp.generated.resources.Res
import ingenieria_alimentacion.composeapp.generated.resources.ic_mingcute_delete

@Composable
fun FoodOutflowLineRow(
    line: FoodOutflowLine,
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
                    text = line.stock.foodName,
                    style = AlTheme.typography.bodyStrong,
                    color = AlTheme.colors.textBase,
                )
                Text(
                    text = line.stock.categoryName,
                    style = AlTheme.typography.caption,
                    color = AlTheme.colors.textMuted,
                )
            }

            AlIconButton(
                icon = Res.drawable.ic_mingcute_delete,
                modifier = Modifier.size(48.dp),
                contentDescription = "Quitar ${line.stock.foodName}",
                onClick = onRemove,
                tint = AlTheme.colors.textMuted,
                enabled = enabled,
            )
        }
        Text(
            text = "Disponible: " + formatQuantityWithUnit(line.stock.quantity, line.stock.unit),
            style = AlTheme.typography.label,
            color = AlTheme.colors.textBase,
        )
        MeasureQuantityField(
            value = line.quantity.value,
            error = line.quantity.displayError,
            measure = line.measure,
            baseUnit = line.stock.unit,
            measures = line.stock.measures,
            enabled = enabled,
            onValueChange = onQuantityChange,
            onFocusChange = onQuantityFocusChange,
            onMeasureSelected = onMeasureSelected,
            scrollState = scrollState,
            isImeVisible = isImeVisible,
        )
    }
}
