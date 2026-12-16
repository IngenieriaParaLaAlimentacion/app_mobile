package ar.com.ingenieriaalimentacion.presentation.feature.food.receipt_food_intake

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ar.com.ingenieriaalimentacion.core.design_system.components.button.AlButton
import ar.com.ingenieriaalimentacion.core.design_system.components.button.AlButtonVariant
import ar.com.ingenieriaalimentacion.core.design_system.components.card.AlCard
import ar.com.ingenieriaalimentacion.core.design_system.theme.AlTheme
import ar.com.ingenieriaalimentacion.domain.model.food.ReceiptPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

expect fun decodeReceiptPreview(bytes: ByteArray): ImageBitmap?

private data class ReceiptPreview(val bitmap: ImageBitmap?)

@Composable
fun ReceiptPhotoPreview(
    photo: ReceiptPhoto,
    token: Int,
    onRemove: () -> Unit,
    onChange: (() -> Unit)? = null,
    removable: Boolean = true,
) {
    val preview by key(token) {
        produceState<ReceiptPreview?>(null) {
            value = withContext(Dispatchers.Default) { ReceiptPreview(decodeReceiptPreview(photo.bytes)) }
        }
    }
    AlCard(Modifier.fillMaxWidth(), contentPadding = AlTheme.spacing.md) {
        Column(verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.md)) {
            val bitmap = preview?.bitmap
            when {
                preview == null -> Text("Cargando foto…", color = AlTheme.colors.textMuted)
                bitmap != null -> Image(bitmap, contentDescription = "Recibo seleccionado",
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp))
                else -> Text("No se pudo mostrar la vista previa del recibo.", color = AlTheme.colors.textMuted)
            }
            Text("${photo.fileName} · ${photo.size / 1024} KB",
                style = AlTheme.typography.caption, color = AlTheme.colors.textMuted)
            if (onChange != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(AlTheme.spacing.sm)) {
                    AlButton(onClick = onChange, modifier = Modifier.weight(1f).heightIn(min = 48.dp), fullWidth = true,
                        variant = AlButtonVariant.Outline) { Text("Cambiar foto") }
                    AlButton(onClick = onRemove, enabled = removable, modifier = Modifier.weight(1f).heightIn(min = 48.dp), fullWidth = true,
                        variant = AlButtonVariant.Outline) { Text("Quitar foto") }
                }
            } else {
                AlButton(onClick = onRemove, enabled = removable, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), fullWidth = true,
                    variant = AlButtonVariant.Outline) { Text("Quitar foto") }
            }
        }
    }
}
