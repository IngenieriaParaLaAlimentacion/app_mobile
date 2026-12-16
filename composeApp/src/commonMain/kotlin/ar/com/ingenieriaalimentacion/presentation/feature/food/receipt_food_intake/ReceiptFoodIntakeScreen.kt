package ar.com.ingenieriaalimentacion.presentation.feature.food.receipt_food_intake

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.TextButton
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import ar.com.ingenieriaalimentacion.core.design_system.components.input.alInputGroup
import ar.com.ingenieriaalimentacion.core.design_system.components.input.alInputScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.com.ingenieriaalimentacion.core.design_system.components.banner.AlBannerVariant
import ar.com.ingenieriaalimentacion.core.design_system.components.banner.AlInlineBanner
import ar.com.ingenieriaalimentacion.core.design_system.components.button.AlButton
import ar.com.ingenieriaalimentacion.core.design_system.components.button.AlButtonVariant
import ar.com.ingenieriaalimentacion.core.design_system.components.button.AlIconButton
import ar.com.ingenieriaalimentacion.core.design_system.components.card.AlCard
import ar.com.ingenieriaalimentacion.core.design_system.components.dialog.AlConfirmDialog
import ar.com.ingenieriaalimentacion.core.design_system.components.input.AlAutocompleteInput
import ar.com.ingenieriaalimentacion.core.design_system.components.input.AlInput
import ar.com.ingenieriaalimentacion.core.design_system.components.input.AlSuggestion
import ar.com.ingenieriaalimentacion.core.design_system.components.input.DateVisualTransformation
import ar.com.ingenieriaalimentacion.core.design_system.components.scaffold.AlScaffold
import ar.com.ingenieriaalimentacion.core.design_system.components.top_app_bar.AlBackTopAppBar
import ar.com.ingenieriaalimentacion.core.design_system.theme.AlTheme
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.IntakeProvenanceFields
import ar.com.ingenieriaalimentacion.presentation.feature.food.components.MeasureQuantityField
import ar.com.ingenieriaalimentacion.domain.model.food.ReceiptError
import ar.com.ingenieriaalimentacion.domain.model.food.ReceiptPhoto
import com.komoui.components.Spinner
import ingenieria_alimentacion.composeapp.generated.resources.Res
import ingenieria_alimentacion.composeapp.generated.resources.ic_mingcute_delete
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ReceiptFoodIntakeScreenRoot(
    initialSource: ReceiptCaptureSource?,
    navigate: (ReceiptFoodIntakeDestination) -> Unit,
    viewModel: ReceiptFoodIntakeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var initialCapturePending by remember(initialSource) { mutableStateOf(initialSource != null) }
    val picker = rememberReceiptImagePicker { result ->
        val wasInitialCapture = initialCapturePending
        initialCapturePending = false
        if (wasInitialCapture && result == null) {
            viewModel.onAction(ReceiptFoodIntakeAction.BackClick)
        } else {
            viewModel.onAction(ReceiptFoodIntakeAction.PhotoPicked(result))
        }
    }
    LaunchedEffect(initialSource) {
        when (initialSource) {
            ReceiptCaptureSource.Camera -> picker.launchCamera()
            ReceiptCaptureSource.Gallery -> picker.launchGallery()
            null -> Unit
        }
    }
    LaunchedEffect(state.destination) { state.destination?.let { navigate(it); viewModel.clearDestination() } }
    if (!initialCapturePending) {
        ReceiptFoodIntakeScreen(state, viewModel.previewPhoto()) { action ->
            when (action) {
                ReceiptFoodIntakeAction.CameraClick -> picker.launchCamera()
                ReceiptFoodIntakeAction.GalleryClick -> picker.launchGallery()
                else -> viewModel.onAction(action)
            }
        }
    }
}

@Composable
fun ReceiptFoodIntakeScreen(
    state: ReceiptFoodIntakeState,
    photo: ReceiptPhoto?,
    onAction: (ReceiptFoodIntakeAction) -> Unit,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(state.step) { scroll.scrollTo(0) }
    var showSourceSheet by remember { mutableStateOf(false) }
    AlScaffold {
        Column(Modifier.fillMaxSize().imePadding()) {
            AlBackTopAppBar(title = "Ingreso desde recibo", onBackClick = {
                onAction(ReceiptFoodIntakeAction.BackClick)
            }, enabled = !state.isSubmitting)
            Column(Modifier.weight(1f).alInputScroll(scroll).padding(AlTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.md)) {
                if (state.isLoadingProfile) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Spinner() }
                } else if (state.profileError != null) {
                    AlInlineBanner(state.profileError, variant = AlBannerVariant.Danger)
                    AlButton(onClick = { onAction(ReceiptFoodIntakeAction.RetryProfile) }) { Text("Reintentar") }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.xs)) {
                        Text("Establecimiento", style = AlTheme.typography.label,
                            color = AlTheme.colors.textMuted)
                        Text(state.selectedEstablishment?.name.orEmpty(), style = AlTheme.typography.body,
                            color = AlTheme.colors.textBase)
                    }
                }
                if (!state.isOnline) AlInlineBanner("Necesitás conexión para procesar y guardar el recibo.",
                    variant = AlBannerVariant.Danger)
                if (state.step != ReceiptStep.Review) {
                    state.error?.let { AlInlineBanner(it, variant = AlBannerVariant.Danger) }
                }
                when (state.step) {
                    ReceiptStep.Choose -> {
                        ReceiptPhotoHeading()
                        SourceChoices { showSourceSheet = true }
                    }
                    ReceiptStep.Preview -> {
                        ReceiptPhotoHeading()
                        if (photo != null) ReceiptPhotoPreview(
                            photo = photo,
                            token = state.photoToken,
                            onRemove = { onAction(ReceiptFoodIntakeAction.RemovePhoto) },
                            onChange = { showSourceSheet = true },
                        )
                    }
                    ReceiptStep.Processing -> {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AlTheme.spacing.sm)) {
                            Spinner(size = 24.dp)
                            Text("Analizando el recibo…", style = AlTheme.typography.body,
                                color = AlTheme.colors.textMuted)
                        }
                        AlButton(onClick = { onAction(ReceiptFoodIntakeAction.CancelAnalysis) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            variant = AlButtonVariant.Outline) { Text("Cancelar") }
                    }
                    ReceiptStep.Review -> ReviewForm(state, photo, scroll, onAction)
                }
            }
            if (state.step == ReceiptStep.Review) {
                ReviewFooter(state, onAction)
            }
            if (state.step == ReceiptStep.Preview) {
                HorizontalDivider(color = AlTheme.colors.border)
                Column(Modifier.fillMaxWidth().padding(horizontal = AlTheme.spacing.md)
                    .padding(top = AlTheme.spacing.md, bottom = AlTheme.spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.sm)) {
                    AlButton(onClick = { onAction(ReceiptFoodIntakeAction.Analyze) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), fullWidth = true,
                        enabled = state.isOnline && state.selectedEstablishment != null) {
                        Text("Procesar recibo")
                    }
                    AlButton(onClick = { onAction(ReceiptFoodIntakeAction.ManualFallback) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), fullWidth = true,
                        variant = AlButtonVariant.Outline) {
                        Text("Cargar manualmente con esta foto")
                    }
                }
            }
        }
    }
    AlConfirmDialog(open = state.showDiscardDialog, title = "Descartar recibo",
        description = "Se perderán la foto y los alimentos cargados.", confirmText = "Descartar",
        onConfirm = { onAction(ReceiptFoodIntakeAction.ConfirmDiscard) },
        onDismiss = { onAction(ReceiptFoodIntakeAction.CancelDiscard) })
    if (showSourceSheet) ReceiptPhotoSourceSheet(
        onDismiss = { showSourceSheet = false },
        onSourceSelected = { source ->
            showSourceSheet = false
            onAction(when (source) {
                ReceiptCaptureSource.Camera -> ReceiptFoodIntakeAction.CameraClick
                ReceiptCaptureSource.Gallery -> ReceiptFoodIntakeAction.GalleryClick
            })
        },
    )
}

@Composable
private fun SourceChoices(open: () -> Unit) {
    AlCard(Modifier.fillMaxWidth(), contentPadding = AlTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.md)) {
            Text("Todavía no hay una foto seleccionada", style = AlTheme.typography.body,
                color = AlTheme.colors.textMuted)
            AlButton(onClick = open, modifier = Modifier.fillMaxWidth(), fullWidth = true) {
                Text("Elegir foto")
            }
        }
    }
}

@Composable
private fun ReceiptPhotoHeading() {
    Column(verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.sm)) {
        Text("Foto del recibo", style = AlTheme.typography.subtitle,
            color = AlTheme.colors.textBase)
        Text("Revisá que el recibo esté completo y que el texto se pueda leer.",
            style = AlTheme.typography.body, color = AlTheme.colors.textMuted)
    }
}

@Composable
private fun ReviewForm(
    state: ReceiptFoodIntakeState,
    photo: ReceiptPhoto?,
    scroll: ScrollState,
    onAction: (ReceiptFoodIntakeAction) -> Unit,
) {
    val editable = !state.submissionLocked && !state.isSubmitting
    val ime = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var showPhoto by remember(state.photoToken) { mutableStateOf(false) }
    if (photo != null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (val count = state.lines.size) {
                    0 -> "Carga manual"
                    1 -> "1 alimento"
                    else -> "$count alimentos"
                },
                modifier = Modifier.weight(1f),
                style = AlTheme.typography.subtitle,
                color = AlTheme.colors.textBase,
            )
            TextButton(onClick = { showPhoto = !showPhoto }) {
                Text(if (showPhoto) "Ocultar recibo" else "Ver recibo", color = AlTheme.colors.accent)
            }
        }
        if (showPhoto) ReceiptPhotoPreview(photo, state.photoToken,
            onRemove = { onAction(ReceiptFoodIntakeAction.RemovePhoto) }, removable = editable)
    }
    if (state.lines.isEmpty()) {
        Text(state.proposalMessage ?: "Agregá los alimentos del recibo.",
            style = AlTheme.typography.body, color = AlTheme.colors.textMuted)
    }
    AlInput(label = "Fecha de recepción", value = state.date.value,
        onValueChange = { onAction(ReceiptFoodIntakeAction.DateChanged(it)) },
        onFocusChange = { onAction(ReceiptFoodIntakeAction.DateFocusChanged(it)) },
        visualTransformation = DateVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        scrollState = scroll, isImeVisible = ime,
        placeholder = "DD/MM/AAAA", error = state.date.displayError, enabled = editable)
    IntakeProvenanceFields(
        origin = state.originType, isRecurring = state.isRecurring,
        originError = state.originError, recurrenceError = state.recurrenceError,
        enabled = editable,
        onOriginSelected = { onAction(ReceiptFoodIntakeAction.OriginSelected(it)) },
        onRecurrenceSelected = { onAction(ReceiptFoodIntakeAction.RecurrenceSelected(it)) },
    )
    state.lines.forEach { line ->
        key(line.id) {
            ReviewLine(line, state, editable, scroll, ime, onAction)
        }
    }
    AlButton(onClick = { onAction(ReceiptFoodIntakeAction.AddLine) },
        variant = AlButtonVariant.Outline, enabled = editable,
        modifier = Modifier.heightIn(min = 48.dp)) { Text("Agregar alimento") }
    Column(verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.xs)) {
        AlInput(label = "Comentarios (opcional)", value = state.comments.value,
            onValueChange = { onAction(ReceiptFoodIntakeAction.CommentsChanged(it)) },
            onFocusChange = { onAction(ReceiptFoodIntakeAction.CommentsFocusChanged(it)) },
            placeholder = "Nombre del donante o descripción",
            scrollState = scroll, isImeVisible = ime,
            error = state.comments.displayError, enabled = editable, singleLine = false)
        Text("${state.comments.value.length}/500", modifier = Modifier.align(Alignment.End),
            style = AlTheme.typography.caption, color = AlTheme.colors.textMuted)
    }
}

@Composable
private fun ReviewLine(
    line: ReceiptReviewLine,
    state: ReceiptFoodIntakeState,
    editable: Boolean,
    scroll: ScrollState,
    ime: Boolean,
    onAction: (ReceiptFoodIntakeAction) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var expanded by remember(line.reviewed) { mutableStateOf(false) }
    val food = line.food
    AlCard(Modifier.fillMaxWidth().alInputGroup()) {
        if (line.reviewed && !expanded && food != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.xs)) {
                    Text(food.name, style = AlTheme.typography.bodyStrong, color = AlTheme.colors.textBase)
                    Text("✓ Revisado · ${line.quantityLabel().orEmpty()}", style = AlTheme.typography.label,
                        color = AlTheme.colors.accent)
                }
                TextButton(onClick = { expanded = true }, enabled = editable) {
                    Text("Editar", color = AlTheme.colors.accent)
                }
            }
            return@AlCard
        }
        Column(verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.xs)) {
                    Text(line.description ?: "Nuevo alimento", style = AlTheme.typography.subtitle,
                        color = AlTheme.colors.textBase)
                    line.quantityLabel()?.let {
                        Text(it, style = AlTheme.typography.label, color = AlTheme.colors.textMuted)
                    }
                }
                AlIconButton(icon = Res.drawable.ic_mingcute_delete, modifier = Modifier.size(48.dp),
                    contentDescription = "Quitar ${food?.name ?: line.description ?: "alimento"}",
                    onClick = { onAction(ReceiptFoodIntakeAction.LineRemoved(line.id)) },
                    tint = AlTheme.colors.textMuted, enabled = editable)
            }
            val isSearching = state.searchLineId == line.id
            line.resolutionError?.let { Text(it, color = AlTheme.colors.danger) }
            val suggestions = remember(isSearching, state.search.results) {
                if (isSearching) state.search.results.map {
                    AlSuggestion(it.id, it.name, it.categoryName, it.unit.shortLabel)
                } else emptyList()
            }
            AlAutocompleteInput(
                label = "Alimento", scrollState = scroll, isImeVisible = ime,
                value = if (isSearching) state.search.query else line.food?.name.orEmpty(),
                placeholder = "Buscá por nombre",
                onValueChange = { onAction(ReceiptFoodIntakeAction.FoodSearchChanged(line.id, it)) },
                onFocusChange = { onAction(ReceiptFoodIntakeAction.FoodSearchFocusChanged(line.id, it)) },
                suggestions = suggestions, expanded = isSearching && state.search.isExpanded,
                isLoading = isSearching && state.search.isSearching,
                enabled = editable && state.isOnline,
                errorText = "No se pudo buscar en el catálogo.".takeIf { isSearching && state.search.error },
                onRetry = { onAction(ReceiptFoodIntakeAction.SearchRetry) },
                footer = state.search.footer.takeIf { isSearching },
                onSuggestionClick = { suggestion -> state.search.results.firstOrNull { it.id == suggestion.id }
                    ?.let { onAction(ReceiptFoodIntakeAction.FoodPicked(line.id, it)); focusManager.clearFocus() } })
            if (food == null) {
                AlInput(label = "Cantidad (elegí alimento)", value = line.quantity.value,
                    onValueChange = {}, error = line.quantity.displayError, enabled = false)
            } else {
                MeasureQuantityField(
                    scrollState = scroll, isImeVisible = ime,
                    value = line.quantity.value,
                    error = line.quantity.displayError,
                    measure = line.measureFor(food),
                    baseUnit = food.unit,
                    measures = food.measures,
                    enabled = editable,
                    onValueChange = { onAction(ReceiptFoodIntakeAction.QuantityChanged(line.id, it)) },
                    onFocusChange = { onAction(ReceiptFoodIntakeAction.QuantityFocusChanged(line.id, it)) },
                    onMeasureSelected = { onAction(ReceiptFoodIntakeAction.MeasureSelected(line.id, it)) },
                )
            }
            AlButton(
                onClick = {
                    focusManager.clearFocus()
                    expanded = false
                    onAction(ReceiptFoodIntakeAction.LineConfirmed(line.id))
                },
                modifier = Modifier.heightIn(min = 48.dp),
                variant = AlButtonVariant.Outline,
                enabled = editable && food != null,
            ) { Text(if (line.reviewed) "Cerrar edición" else "Marcar como revisado") }
        }
    }
}

@Composable
private fun ReviewFooter(state: ReceiptFoodIntakeState, onAction: (ReceiptFoodIntakeAction) -> Unit) {
    val focusManager = LocalFocusManager.current
    HorizontalDivider(color = AlTheme.colors.border)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = AlTheme.spacing.md, vertical = AlTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(AlTheme.spacing.sm),
    ) {
        if (state.submitFailureKind != null) {
            state.error?.let { AlInlineBanner(it, variant = AlBannerVariant.Danger) }
        } else {
            val progress = "${state.reviewedCount} de ${state.lines.size} revisados"
            val hint = state.reviewHint
            Text(if (hint == null) progress else "$progress · $hint",
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = AlTheme.typography.label, color = AlTheme.colors.textMuted)
        }
        val action = when (state.submitFailureKind) {
            null -> ReceiptFoodIntakeAction.Submit
            ReceiptError.Retryable -> ReceiptFoodIntakeAction.RetrySubmit
            else -> ReceiptFoodIntakeAction.ReviseAfterFailure
        }
        AlButton(
            onClick = { focusManager.clearFocus(); onAction(action) },
            modifier = Modifier.heightIn(min = 48.dp),
            fullWidth = true,
            enabled = when (state.submitFailureKind) {
                null -> state.readyToSave
                ReceiptError.Retryable -> state.isOnline
                else -> true
            },
            loading = state.isSubmitting,
        ) {
            Text(when {
                state.isSubmitting -> "Guardando…"
                state.saved -> "Ingreso guardado"
                state.submitFailureKind == null -> "Guardar ingreso"
                state.submitFailureKind == ReceiptError.Retryable -> "Reintentar guardado"
                else -> "Revisar datos"
            })
        }
    }
}
