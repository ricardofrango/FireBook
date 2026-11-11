package com.ricardofrango.firebook.presentation.extinguisher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherPhoto
import com.ricardofrango.firebook.extinguishers.domain.PhotoError
import com.ricardofrango.firebook.presentation.common.formatDate
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_cancel
import firebook.app.shared.generated.resources.action_close
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.extinguisher_section_photos
import firebook.app.shared.generated.resources.photo_add
import firebook.app.shared.generated.resources.photo_choose_gallery
import firebook.app.shared.generated.resources.photo_choose_other
import firebook.app.shared.generated.resources.photo_delete
import firebook.app.shared.generated.resources.photo_delete_error
import firebook.app.shared.generated.resources.photo_delete_kept
import firebook.app.shared.generated.resources.photo_delete_question_equipment
import firebook.app.shared.generated.resources.photo_delete_question_location
import firebook.app.shared.generated.resources.photo_error_connection
import firebook.app.shared.generated.resources.photo_error_size
import firebook.app.shared.generated.resources.photo_error_type
import firebook.app.shared.generated.resources.photo_error_unexpected
import firebook.app.shared.generated.resources.photo_hint
import firebook.app.shared.generated.resources.photo_kind_equipment
import firebook.app.shared.generated.resources.photo_kind_location
import firebook.app.shared.generated.resources.photo_load_error
import firebook.app.shared.generated.resources.photo_meta
import firebook.app.shared.generated.resources.photo_none
import firebook.app.shared.generated.resources.photo_open
import firebook.app.shared.generated.resources.photo_replace
import firebook.app.shared.generated.resources.photo_sheet_title
import firebook.app.shared.generated.resources.photo_take
import firebook.app.shared.generated.resources.photo_title_equipment
import firebook.app.shared.generated.resources.photo_title_location
import firebook.app.shared.generated.resources.photo_uploading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

// The viewer is always dark, in both themes, so the photo stands out
private val ViewerBackground = Color(0xFF0B0E12)
private val ViewerText = Color(0xFFF2F4F7)
private val ViewerSubtext = Color(0xFFB7C0CC)
private val ViewerDelete = Color(0xFFB3261E)

private val SlotShape = RoundedCornerShape(12.dp)

internal val PhotoKind.label: StringResource
    get() = when (this) {
        PhotoKind.EQUIPMENT -> Res.string.photo_kind_equipment
        PhotoKind.LOCATION -> Res.string.photo_kind_location
    }

/**
 * "Fotografias": the equipment and location photos side by side (REQUIREMENTS section 4.4). With [canEdit] an empty
 * slot offers "Adicionar foto"; otherwise it says "Sem foto". A photo opens full screen.
 */
@Composable
internal fun PhotosSection(
    slots: Map<PhotoKind, PhotoSlot>,
    canEdit: Boolean,
    onAdd: (PhotoKind) -> Unit,
    onOpen: (PhotoKind) -> Unit,
    onRetry: (PhotoKind) -> Unit,
) {
    val wide = LocalWideLayout.current
    // On wide screens two 4:3 photos across the whole page would be huge
    Column(modifier = if (wide) Modifier.widthIn(max = 720.dp) else Modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.extinguisher_section_photos),
            style = if (wide) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
            color = if (wide) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(if (wide) 20.dp else 12.dp)) {
            PhotoKind.entries.forEach { kind ->
                PhotoSlotView(
                    kind = kind,
                    slot = slots[kind] ?: PhotoSlot.Empty,
                    canEdit = canEdit,
                    showHint = wide,
                    onAdd = { onAdd(kind) },
                    onOpen = { onOpen(kind) },
                    onRetry = { onRetry(kind) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PhotoSlotView(
    kind: PhotoKind,
    slot: PhotoSlot,
    canEdit: Boolean,
    showHint: Boolean,
    onAdd: () -> Unit,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier,
) {
    val label = stringResource(kind.label)
    Column(modifier = modifier) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // 4:3; boxes with a message may grow taller to fit it
            val height = maxWidth * 0.75f
            val box = Modifier.fillMaxWidth().heightIn(min = height).clip(SlotShape)
            when (slot) {
                PhotoSlot.Empty -> EmptySlot(canEdit, box, onAdd)
                is PhotoSlot.Loading -> Box(box.height(height).background(MaterialTheme.colorScheme.surfaceVariant))
                is PhotoSlot.Shown -> Thumbnail(slot.image, stringResource(Res.string.photo_open, label), box.height(height), onOpen)
                is PhotoSlot.LoadFailed -> MessageSlot(
                    icon = FireBookIcons.ImageOff,
                    message = stringResource(Res.string.photo_load_error),
                    action = stringResource(Res.string.action_retry),
                    onAction = onRetry,
                    container = MaterialTheme.colorScheme.surfaceVariant,
                    content = MaterialTheme.colorScheme.onSurfaceVariant,
                    border = MaterialTheme.colorScheme.outlineVariant,
                    modifier = box,
                )
                is PhotoSlot.Uploading -> UploadingSlot(slot.progress, box)
                is PhotoSlot.UploadFailed -> MessageSlot(
                    icon = FireBookIcons.Warning,
                    message = stringResource(slot.error.message),
                    action = stringResource(if (slot.canRetry) Res.string.action_retry else Res.string.photo_choose_other),
                    onAction = if (slot.canRetry) onRetry else onAdd,
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                    border = MaterialTheme.colorScheme.error,
                    modifier = box,
                )
            }
        }
        Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            val meta = when (slot) {
                is PhotoSlot.Loading -> slot.photo.meta()
                is PhotoSlot.Shown -> slot.photo.meta()
                is PhotoSlot.LoadFailed -> slot.photo.meta()
                PhotoSlot.Empty -> if (canEdit && showHint) stringResource(Res.string.photo_hint) else null
                else -> null
            }
            if (meta != null) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "14/09/2026 · Ana Mendes" */
@Composable
private fun ExtinguisherPhoto.meta(): String = stringResource(Res.string.photo_meta, formatDate(uploadedAt), uploadedBy.name)

private val PhotoError.message: StringResource
    get() = when (this) {
        PhotoError.UNSUPPORTED_TYPE -> Res.string.photo_error_type
        PhotoError.TOO_LARGE -> Res.string.photo_error_size
        PhotoError.NO_CONNECTION -> Res.string.photo_error_connection
        PhotoError.NOT_FOUND, PhotoError.UNEXPECTED -> Res.string.photo_error_unexpected
    }

@Composable
private fun EmptySlot(canEdit: Boolean, modifier: Modifier, onAdd: () -> Unit) {
    val color = if (canEdit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface, SlotShape)
            .dashedBorder(MaterialTheme.colorScheme.outline, 12.dp)
            .then(if (canEdit) Modifier.clickable(role = Role.Button, onClick = onAdd) else Modifier)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(if (canEdit) FireBookIcons.Camera else FireBookIcons.ImageOff, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Text(
            stringResource(if (canEdit) Res.string.photo_add else Res.string.photo_none),
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

@Composable
private fun Thumbnail(image: ByteArray, description: String, modifier: Modifier, onOpen: () -> Unit) {
    val decoded by rememberDecoded(image)
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        when (val result = decoded) {
            null -> Unit
            is Decoded.Image -> Image(result.bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Decoded.Failed -> Icon(FireBookIcons.ImageOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UploadingSlot(progress: Float, modifier: Modifier) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface, SlotShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, SlotShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(Res.string.photo_uploading), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        Text("${(progress * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearProgressIndicator(
            progress = { progress },
            strokeCap = StrokeCap.Round,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().height(6.dp),
        )
    }
}

@Composable
private fun MessageSlot(
    icon: ImageVector,
    message: String,
    action: String,
    onAction: () -> Unit,
    container: Color,
    content: Color,
    border: Color,
    modifier: Modifier,
) {
    Column(
        modifier = modifier
            .background(container, SlotShape)
            .border(1.dp, border, SlotShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Text(message, style = MaterialTheme.typography.bodySmall, color = content, textAlign = TextAlign.Center)
        TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 40.dp)) {
            Text(action, style = MaterialTheme.typography.labelMedium, color = content, textDecoration = TextDecoration.Underline)
        }
    }
}

private fun Modifier.dashedBorder(color: Color, radius: Dp) = drawBehind {
    val width = 1.5.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(width / 2, width / 2),
        size = Size(size.width - width, size.height - width),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
    )
}

private sealed interface Decoded {
    class Image(val bitmap: ImageBitmap) : Decoded
    data object Failed : Decoded
}

/** [image] decoded off the main thread; null while decoding. */
@OptIn(ExperimentalResourceApi::class)
@Composable
private fun rememberDecoded(image: ByteArray) = produceState<Decoded?>(null, image) {
    value = withContext(Dispatchers.Default) {
        runCatching { Decoded.Image(image.decodeToImageBitmap()) }.getOrElse { Decoded.Failed }
    }
}

/** "Adicionar foto" on phones: the camera or the gallery. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddPhotoSheet(kind: PhotoKind, onTakePhoto: () -> Unit, onChoosePhoto: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text(
                stringResource(Res.string.photo_sheet_title, stringResource(kind.label)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp).semantics { heading() },
            )
            listOf(
                Triple(FireBookIcons.Camera, Res.string.photo_take, onTakePhoto),
                Triple(FireBookIcons.Image, Res.string.photo_choose_gallery, onChoosePhoto),
            ).forEach { (icon, text, onClick) ->
                ListItem(
                    headlineContent = { Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface) },
                    leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.heightIn(min = 56.dp).clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onClick),
                )
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.action_cancel), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * A photo full screen on phones, in a large dialog on wide screens, always dark. With [canEdit], "Substituir" and
 * "Eliminar" (which asks first).
 */
@Composable
internal fun PhotoViewerDialog(
    viewer: PhotoViewer,
    slot: PhotoSlot.Shown,
    extinguisherNumber: String,
    canEdit: Boolean,
    onClose: () -> Unit,
    onReplace: () -> Unit,
    onAskDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onDelete: () -> Unit,
) {
    val wide = LocalWideLayout.current
    val shape = if (wide) RoundedCornerShape(16.dp) else RectangleShape
    val title = stringResource(if (viewer.kind == PhotoKind.EQUIPMENT) Res.string.photo_title_equipment else Res.string.photo_title_location, extinguisherNumber)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = (if (wide) Modifier.widthIn(max = 1040.dp).fillMaxWidth(0.85f).fillMaxHeight(0.85f) else Modifier.fillMaxSize())
                .clip(shape)
                .background(ViewerBackground)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(FireBookIcons.Close, contentDescription = stringResource(Res.string.action_close), tint = ViewerText)
                }
                Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = ViewerText, modifier = Modifier.semantics { heading() })
                    Text(slot.photo.meta(), style = MaterialTheme.typography.bodySmall, color = ViewerSubtext)
                }
            }
            val decoded by rememberDecoded(slot.image)
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                when (val result = decoded) {
                    null -> CircularProgressIndicator(color = ViewerText)
                    is Decoded.Image -> Image(result.bitmap, contentDescription = title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().clip(SlotShape))
                    Decoded.Failed -> Icon(FireBookIcons.ImageOff, contentDescription = null, tint = ViewerSubtext, modifier = Modifier.size(56.dp))
                }
            }
            if (canEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, if (wide) Alignment.End else Alignment.Start),
                ) {
                    val buttonModifier = (if (wide) Modifier.widthIn(min = 160.dp) else Modifier.weight(1f)).heightIn(min = 48.dp)
                    OutlinedButton(
                        onClick = onReplace,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, ViewerSubtext),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ViewerText),
                        modifier = buttonModifier,
                    ) {
                        Icon(FireBookIcons.Camera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(Res.string.photo_replace), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                    }
                    Button(
                        onClick = onAskDelete,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = ViewerDelete, contentColor = Color.White),
                        modifier = buttonModifier,
                    ) {
                        Icon(FireBookIcons.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(Res.string.photo_delete), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        if (viewer.confirmingDelete) DeletePhotoDialog(viewer, onCancelDelete, onDelete)
    }
}

/** "Eliminar a foto do equipamento? Fica guardada no histórico." */
@Composable
private fun DeletePhotoDialog(viewer: PhotoViewer, onCancel: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Text(
                stringResource(if (viewer.kind == PhotoKind.EQUIPMENT) Res.string.photo_delete_question_equipment else Res.string.photo_delete_question_location),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.photo_delete_kept), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (viewer.deleteError != null) {
                    Text(stringResource(Res.string.photo_delete_error), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDelete,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                if (viewer.deleting) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                } else {
                    Text(stringResource(Res.string.photo_delete), style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, enabled = !viewer.deleting, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.action_cancel), style = MaterialTheme.typography.labelLarge)
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
    )
}
