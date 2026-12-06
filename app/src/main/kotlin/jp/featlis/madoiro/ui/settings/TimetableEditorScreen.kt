package jp.featlis.madoiro.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.context.TrainTimetableMatcher
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainDirection
import jp.featlis.madoiro.domain.model.TrainOrigin
import jp.featlis.madoiro.domain.model.TrainSchedule
import jp.featlis.madoiro.domain.model.TrainTimeFormatter
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens

private sealed interface TrainDialogState {
    data object Add : TrainDialogState
    data class Edit(val schedule: TrainSchedule) : TrainDialogState
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimetableEditorScreen(
    palette: ResolvedScenePalette,
    allSchedules: List<TrainSchedule>,
    onAddUserTrain: (
        direction: TrainDirection,
        dayType: TrainDayType,
        departureMinutes: Int,
        arrivalMinutes: Int?,
        destination: String,
        trainType: String,
        requiresTransferAtOita: Boolean,
    ) -> Unit,
    onUpdateTrain: (TrainSchedule) -> Unit,
    onDeleteTrain: (TrainSchedule) -> Unit,
    onResetPreset: (TrainDirection, TrainDayType) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedDirection by remember { mutableStateOf(TrainDirection.BEPPU_TO_TAKAJO) }
    var selectedDayType by remember { mutableStateOf(TrainDayType.WEEKDAY) }
    var dialogState by remember { mutableStateOf<TrainDialogState?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val activeTrains = remember(allSchedules, selectedDirection, selectedDayType) {
        TrainTimetableMatcher.mergeForSlot(
            allSchedules = allSchedules,
            direction = selectedDirection,
            dayType = selectedDayType,
        )
    }

    BackHandler(enabled = dialogState != null || showResetConfirm) {
        when {
            showResetConfirm -> showResetConfirm = false
            dialogState != null -> dialogState = null
        }
    }

    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)
    val cardBg = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EditorFilterChip(
                        label = "別府→高城",
                        selected = selectedDirection == TrainDirection.BEPPU_TO_TAKAJO,
                        palette = palette,
                        onClick = { selectedDirection = TrainDirection.BEPPU_TO_TAKAJO },
                    )
                    EditorFilterChip(
                        label = "高城→別府",
                        selected = selectedDirection == TrainDirection.TAKAJO_TO_BEPPU,
                        palette = palette,
                        onClick = { selectedDirection = TrainDirection.TAKAJO_TO_BEPPU },
                    )
                    EditorFilterChip(
                        label = "平日",
                        selected = selectedDayType == TrainDayType.WEEKDAY,
                        palette = palette,
                        onClick = { selectedDayType = TrainDayType.WEEKDAY },
                    )
                    EditorFilterChip(
                        label = "土休日",
                        selected = selectedDayType == TrainDayType.HOLIDAY,
                        palette = palette,
                        onClick = { selectedDayType = TrainDayType.HOLIDAY },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { dialogState = TrainDialogState.Add },
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = onAccent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(text = "便を追加", fontWeight = FontWeight.Medium)
                    }
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(text = "プリセットに戻す", fontWeight = FontWeight.Medium)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("timetable_editor_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (activeTrains.isEmpty()) {
                    item(key = "empty") {
                        Surface(
                            shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
                            color = cardBg,
                            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.20f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "この区間の便はまだ登録されていません",
                                style = MaterialTheme.typography.bodyMedium,
                                color = secondaryInk,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                } else {
                    items(
                        items = activeTrains,
                        key = { "${it.id}_${it.presetKey ?: "u"}_${it.departureMinutes}" },
                    ) { train ->
                        TrainEditorRow(
                            train = train,
                            palette = palette,
                            onEdit = { dialogState = TrainDialogState.Edit(train) },
                            onDelete = { onDeleteTrain(train) },
                        )
                    }
                }
            }
        }

        val currentDialog = dialogState
        if (currentDialog != null) {
            TrainAddEditDialog(
                palette = palette,
                initialSchedule = (currentDialog as? TrainDialogState.Edit)?.schedule,
                defaultDestination = if (selectedDirection == TrainDirection.BEPPU_TO_TAKAJO) "大分" else "別府",
                onDismiss = { dialogState = null },
                onSave = { depMinutes, arrMinutes, destination, trainType, requiresTransfer ->
                    when (currentDialog) {
                        TrainDialogState.Add -> {
                            onAddUserTrain(
                                selectedDirection,
                                selectedDayType,
                                depMinutes,
                                arrMinutes,
                                destination,
                                trainType,
                                requiresTransfer,
                            )
                        }
                        is TrainDialogState.Edit -> {
                            onUpdateTrain(
                                currentDialog.schedule.copy(
                                    departureMinutes = depMinutes,
                                    arrivalMinutes = if (requiresTransfer) null else arrMinutes,
                                    destination = destination,
                                    trainType = trainType,
                                    requiresTransferAtOita = requiresTransfer,
                                    transferNote = if (requiresTransfer) {
                                        currentDialog.schedule.transferNote?.takeIf { it.isNotBlank() } ?: "大分乗換"
                                    } else {
                                        null
                                    },
                                ),
                            )
                        }
                    }
                    dialogState = null
                },
            )
        }

        if (showResetConfirm) {
            ResetPresetConfirmDialog(
                palette = palette,
                onDismiss = { showResetConfirm = false },
                onConfirm = {
                    onResetPreset(selectedDirection, selectedDayType)
                    showResetConfirm = false
                },
            )
        }
    }
}

@Composable
private fun TrainEditorRow(
    train: TrainSchedule,
    palette: ResolvedScenePalette,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val cardBg = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha)
    val shape = RoundedCornerShape(MadoiroShapeTokens.CardCorner)

    val depStr = TrainTimeFormatter.formatMinutes(train.departureMinutes)
    val middlePart = if (train.requiresTransferAtOita) {
        "[大分乗換]"
    } else {
        train.arrivalMinutes?.let { "→ ${TrainTimeFormatter.formatMinutes(it)}" }.orEmpty()
    }
    val summaryLine = buildString {
        append(depStr)
        if (middlePart.isNotEmpty()) {
            append(" ")
            append(middlePart)
        }
        append(" ${train.destination}行 · ${train.trainType}")
    }
    val statusTag = when {
        train.origin == TrainOrigin.USER_ADDED -> "ユーザー追加"
        train.isUserModified -> "編集済"
        else -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(cardBg)
            .border(1.dp, secondaryInk.copy(alpha = 0.20f), shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(MadoiroShapeTokens.TileCorner))
                .clickable(role = Role.Button, onClick = onEdit)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = summaryLine,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = bodyInk,
            )
            if (statusTag != null) {
                Text(
                    text = statusTag,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                )
            }
        }
        OutlinedButton(
            onClick = onDelete,
            shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.30f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = secondaryInk),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .semantics {
                    contentDescription = "$depStr ${train.destination}行を削除"
                },
        ) {
            Text(text = "削除", fontWeight = FontWeight.Normal)
        }
    }
}

@Composable
private fun TrainAddEditDialog(
    palette: ResolvedScenePalette,
    initialSchedule: TrainSchedule?,
    defaultDestination: String,
    onDismiss: () -> Unit,
    onSave: (
        departureMinutes: Int,
        arrivalMinutes: Int?,
        destination: String,
        trainType: String,
        requiresTransferAtOita: Boolean,
    ) -> Unit,
) {
    val isEdit = initialSchedule != null
    var depText by remember(initialSchedule) {
        mutableStateOf(initialSchedule?.let { TrainTimeFormatter.formatMinutes(it.departureMinutes) }.orEmpty())
    }
    var arrText by remember(initialSchedule) {
        mutableStateOf(initialSchedule?.arrivalMinutes?.let { TrainTimeFormatter.formatMinutes(it) }.orEmpty())
    }
    var destText by remember(initialSchedule, defaultDestination) {
        mutableStateOf(initialSchedule?.destination ?: defaultDestination)
    }
    var typeText by remember(initialSchedule) {
        mutableStateOf(initialSchedule?.trainType ?: "普通")
    }
    var requiresTransfer by remember(initialSchedule) {
        mutableStateOf(initialSchedule?.requiresTransferAtOita ?: false)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val cardBg = Color(palette.cardSurfaceArgb)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = bodyInk,
        unfocusedTextColor = bodyInk,
        disabledTextColor = secondaryInk,
        focusedBorderColor = accent,
        unfocusedBorderColor = secondaryInk.copy(alpha = 0.38f),
        disabledBorderColor = secondaryInk.copy(alpha = 0.20f),
        focusedLabelColor = accent,
        unfocusedLabelColor = secondaryInk,
        disabledLabelColor = secondaryInk.copy(alpha = 0.6f),
        cursorColor = accent,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = onDismiss,
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(MadoiroShapeTokens.OuterCorner),
            color = cardBg,
            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isEdit) "便を編集" else "便を追加",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = bodyInk,
                )

                OutlinedTextField(
                    value = depText,
                    onValueChange = {
                        depText = it
                        validationError = null
                    },
                    label = { Text("出発時刻 (HH:mm)") },
                    placeholder = { Text("07:42", color = secondaryInk) },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                EditorFilterChip(
                    label = "大分乗換",
                    selected = requiresTransfer,
                    palette = palette,
                    onClick = {
                        requiresTransfer = !requiresTransfer
                        if (requiresTransfer) {
                            arrText = ""
                        }
                        validationError = null
                    },
                )

                OutlinedTextField(
                    value = arrText,
                    onValueChange = {
                        arrText = it
                        validationError = null
                    },
                    enabled = !requiresTransfer,
                    label = { Text("到着時刻 (HH:mm・任意)") },
                    placeholder = { Text("08:08", color = secondaryInk) },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = destText,
                    onValueChange = {
                        destText = it
                        validationError = null
                    },
                    label = { Text("行先") },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = typeText,
                    onValueChange = {
                        typeText = it
                        validationError = null
                    },
                    label = { Text("種別") },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = bodyInk,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(text = "キャンセル", fontWeight = FontWeight.Normal)
                    }
                    Button(
                        onClick = {
                            val depMin = parseStrictHhMm(depText)
                            if (depMin == null) {
                                validationError = "出発時刻は HH:mm（00:00〜23:59）で入力してください"
                                return@Button
                            }
                            val arrMin = if (requiresTransfer || arrText.isBlank()) {
                                null
                            } else {
                                parseStrictHhMm(arrText) ?: run {
                                    validationError = "到着時刻は HH:mm（00:00〜23:59）で入力してください"
                                    return@Button
                                }
                            }
                            val cleanDest = destText.trim()
                            if (cleanDest.isEmpty()) {
                                validationError = "行先を入力してください"
                                return@Button
                            }
                            val cleanType = typeText.trim().ifEmpty { "普通" }
                            onSave(depMin, arrMin, cleanDest, cleanType, requiresTransfer)
                        },
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = onAccent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(text = "保存", fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResetPresetConfirmDialog(
    palette: ResolvedScenePalette,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cardBg = Color(palette.cardSurfaceArgb)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = onDismiss,
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(MadoiroShapeTokens.OuterCorner),
            color = cardBg,
            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "選択中の区間のプリセット時刻表を初期状態に戻しますか？",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = bodyInk,
                )
                Text(
                    text = "手動追加した便は残ります",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryInk,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                        border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(text = "キャンセル", fontWeight = FontWeight.Normal)
                    }
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = onAccent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text(text = "初期状態に戻す", fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorFilterChip(
    label: String,
    selected: Boolean,
    palette: ResolvedScenePalette,
    onClick: () -> Unit,
) {
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)

    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else secondaryInk.copy(alpha = 0.28f),
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color(palette.cardSurfaceArgb).copy(alpha = palette.cardAlpha * 0.72f),
            labelColor = bodyInk,
            selectedContainerColor = accent.copy(alpha = 0.18f),
            selectedLabelColor = bodyInk,
        ),
        label = {
            Text(
                text = if (selected) "✓ $label" else label,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            )
        },
    )
}

internal fun parseStrictHhMm(raw: String): Int? {
    val trimmed = raw.trim()
    val parts = trimmed.split(":")
    if (parts.size != 2) return null
    val hourStr = parts[0]
    val minStr = parts[1]
    if (hourStr.length !in 1..2 || minStr.length != 2) return null
    val hour = hourStr.toIntOrNull() ?: return null
    val minute = minStr.toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}
