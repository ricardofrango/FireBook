package com.ricardofrango.firebook.presentation.extinguisher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeError
import com.ricardofrango.firebook.presentation.common.locationLine
import com.ricardofrango.firebook.presentation.common.typeLine
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.LinkButton
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_cancel
import firebook.app.shared.generated.resources.action_close
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.customer_form_error_save
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.extinguisher_action_scrap
import firebook.app.shared.generated.resources.extinguisher_action_reactivate
import firebook.app.shared.generated.resources.extinguisher_action_transfer
import firebook.app.shared.generated.resources.extinguisher_error_destination
import firebook.app.shared.generated.resources.extinguisher_error_not_found
import firebook.app.shared.generated.resources.extinguisher_error_number_in_use_destination
import firebook.app.shared.generated.resources.extinguisher_error_replacement
import firebook.app.shared.generated.resources.extinguisher_error_status_changed
import firebook.app.shared.generated.resources.extinguisher_error_too_long
import firebook.app.shared.generated.resources.extinguisher_number
import firebook.app.shared.generated.resources.extinguisher_reactivate_body
import firebook.app.shared.generated.resources.extinguisher_reactivate_title
import firebook.app.shared.generated.resources.extinguisher_reason
import firebook.app.shared.generated.resources.extinguisher_remove_body
import firebook.app.shared.generated.resources.extinguisher_remove_confirm
import firebook.app.shared.generated.resources.extinguisher_remove_hint
import firebook.app.shared.generated.resources.extinguisher_remove_title
import firebook.app.shared.generated.resources.extinguisher_replace_body
import firebook.app.shared.generated.resources.extinguisher_replace_continue
import firebook.app.shared.generated.resources.extinguisher_replace_create
import firebook.app.shared.generated.resources.extinguisher_replace_create_hint
import firebook.app.shared.generated.resources.extinguisher_replace_none
import firebook.app.shared.generated.resources.extinguisher_replace_search
import firebook.app.shared.generated.resources.extinguisher_replace_search_hint
import firebook.app.shared.generated.resources.extinguisher_replace_title
import firebook.app.shared.generated.resources.extinguisher_scrap_body
import firebook.app.shared.generated.resources.extinguisher_scrap_hint
import firebook.app.shared.generated.resources.extinguisher_scrap_missing_reason
import firebook.app.shared.generated.resources.extinguisher_scrap_title
import firebook.app.shared.generated.resources.extinguisher_scrapped_reason
import firebook.app.shared.generated.resources.extinguisher_transfer_body
import firebook.app.shared.generated.resources.extinguisher_transfer_none
import firebook.app.shared.generated.resources.extinguisher_transfer_search
import firebook.app.shared.generated.resources.extinguisher_transfer_title
import firebook.app.shared.generated.resources.extinguisher_transfer_type
import firebook.app.shared.generated.resources.extinguishers_error_load
import firebook.app.shared.generated.resources.loading
import org.jetbrains.compose.resources.stringResource

/** The dialog for [dialog], in the form the design gives it on phones and on wide screens. */
@Composable
fun StatusDialogHost(
    dialog: StatusDialog,
    extinguisher: Extinguisher,
    onDismiss: () -> Unit,
    onReasonChanged: (String) -> Unit,
    onQueryChanged: (String) -> Unit,
    onSelect: (String) -> Unit,
    onRetry: () -> Unit,
    onConfirm: () -> Unit,
    onCreateReplacement: () -> Unit,
) {
    val number = extinguisher.number
    when (dialog) {
        is StatusDialog.Remove -> ReasonDialog(
            title = stringResource(Res.string.extinguisher_remove_title, number),
            body = stringResource(Res.string.extinguisher_remove_body),
            reasonLabel = stringResource(Res.string.extinguisher_reason),
            reasonHint = stringResource(Res.string.extinguisher_remove_hint),
            reason = dialog.reason,
            reasonError = null,
            confirmText = stringResource(Res.string.extinguisher_remove_confirm),
            destructive = false,
            asSheet = !LocalWideLayout.current,
            dialog = dialog,
            onReasonChanged = onReasonChanged,
            onDismiss = onDismiss,
            onConfirm = onConfirm,
        )
        is StatusDialog.Scrap -> ReasonDialog(
            title = stringResource(Res.string.extinguisher_scrap_title, number),
            body = stringResource(Res.string.extinguisher_scrap_body),
            reasonLabel = stringResource(Res.string.extinguisher_scrapped_reason),
            reasonHint = stringResource(Res.string.extinguisher_scrap_hint),
            reason = dialog.reason,
            reasonError = if (dialog.error == StatusChangeError.MISSING_REASON) stringResource(Res.string.extinguisher_scrap_missing_reason) else null,
            confirmText = stringResource(Res.string.extinguisher_action_scrap),
            destructive = true,
            asSheet = false,
            dialog = dialog,
            onReasonChanged = onReasonChanged,
            onDismiss = onDismiss,
            onConfirm = onConfirm,
        )
        is StatusDialog.Reactivate -> CenteredDialog(onDismiss, dialog.working) {
            DialogTitle(stringResource(Res.string.extinguisher_reactivate_title, number))
            DialogBody(stringResource(Res.string.extinguisher_reactivate_body))
            dialog.error?.let { ErrorAlert(stringResource(it.message()), icon = it.icon()) }
            DialogButtons(stringResource(Res.string.extinguisher_action_reactivate), destructive = false, working = dialog.working, onDismiss, onConfirm)
        }
        is StatusDialog.Replace -> ChoiceDialog(
            title = stringResource(Res.string.extinguisher_replace_title, number),
            body = stringResource(Res.string.extinguisher_replace_body, number),
            searchLabel = stringResource(Res.string.extinguisher_replace_search),
            searchHint = stringResource(Res.string.extinguisher_replace_search_hint),
            query = dialog.query,
            onQueryChanged = onQueryChanged,
            loading = dialog.candidates == null && dialog.loadError == null,
            loadError = dialog.loadError,
            emptyMessage = if (dialog.candidates?.isEmpty() == true) stringResource(Res.string.extinguisher_replace_none) else null,
            options = dialog.shown.map { c ->
                Choice(
                    c.id,
                    stringResource(Res.string.extinguisher_number, c.number) + " · " + typeLine(c.agent, c.agentDescription, c.capacity, c.capacityUnit),
                    listOfNotNull(locationLine(c.building, c.block, c.floor, c.zone, c.locationDetail).ifBlank { null }, c.serialNumber).joinToString(" · "),
                )
            },
            selectedId = dialog.selectedId,
            onSelect = onSelect,
            onRetry = onRetry,
            extraAction = stringResource(Res.string.extinguisher_replace_create) to onCreateReplacement,
            extraHint = stringResource(Res.string.extinguisher_replace_create_hint),
            confirmText = stringResource(Res.string.extinguisher_replace_continue),
            dialog = dialog,
            onDismiss = onDismiss,
            onConfirm = onConfirm,
        )
        is StatusDialog.Transfer -> ChoiceDialog(
            title = stringResource(Res.string.extinguisher_transfer_title, number),
            body = stringResource(Res.string.extinguisher_transfer_body),
            searchLabel = stringResource(Res.string.extinguisher_transfer_search),
            // The message under the field already says what to type
            searchHint = null,
            query = dialog.query,
            onQueryChanged = onQueryChanged,
            loading = dialog.searching && dialog.options == null,
            loadError = dialog.loadError,
            emptyMessage = when {
                dialog.options == null -> stringResource(Res.string.extinguisher_transfer_type)
                dialog.options.isEmpty() -> stringResource(Res.string.extinguisher_transfer_none)
                else -> null
            },
            options = dialog.options.orEmpty().map { Choice(it.id, "${it.customerName} · ${it.name}", it.address.line()) },
            selectedId = dialog.selectedId,
            onSelect = onSelect,
            onRetry = onRetry,
            extraAction = null,
            extraHint = null,
            confirmText = stringResource(Res.string.extinguisher_action_transfer),
            dialog = dialog,
            onDismiss = onDismiss,
            onConfirm = onConfirm,
        )
    }
}

private fun Address.line() = listOfNotNull(street, listOfNotNull(postalCode, city).joinToString(" ").ifBlank { null }).joinToString(", ")

private fun StatusChangeError.message() = when (this) {
    StatusChangeError.INVALID_STATUS_CHANGE -> Res.string.extinguisher_error_status_changed
    StatusChangeError.INVALID_REPLACEMENT -> Res.string.extinguisher_error_replacement
    StatusChangeError.INVALID_DESTINATION -> Res.string.extinguisher_error_destination
    StatusChangeError.NUMBER_IN_USE -> Res.string.extinguisher_error_number_in_use_destination
    StatusChangeError.TEXT_TOO_LONG -> Res.string.extinguisher_error_too_long
    StatusChangeError.NOT_FOUND -> Res.string.extinguisher_error_not_found
    StatusChangeError.NO_CONNECTION -> Res.string.customer_form_error_save
    StatusChangeError.MISSING_REASON -> Res.string.extinguisher_scrap_missing_reason
    StatusChangeError.UNEXPECTED -> Res.string.error_unexpected
}

private fun StatusChangeError.icon() = if (this == StatusChangeError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReasonDialog(
    title: String,
    body: String,
    reasonLabel: String,
    reasonHint: String,
    reason: String,
    reasonError: String?,
    confirmText: String,
    destructive: Boolean,
    asSheet: Boolean,
    dialog: StatusDialog,
    onReasonChanged: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val content: @Composable ColumnScope.() -> Unit = {
        DialogTitle(title)
        DialogBody(body)
        FireBookTextField(
            value = reason,
            onValueChange = onReasonChanged,
            label = reasonLabel,
            placeholder = reasonHint,
            enabled = !dialog.working,
            isError = reasonError != null,
            errorMessage = reasonError,
            minHeight = 56.dp,
            singleLine = false,
            modifier = Modifier.fillMaxWidth(),
        )
        dialog.error?.takeIf { it != StatusChangeError.MISSING_REASON }?.let { ErrorAlert(stringResource(it.message()), icon = it.icon()) }
        if (asSheet) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                SecondaryButton(stringResource(Res.string.action_cancel), onClick = onDismiss, enabled = !dialog.working, modifier = Modifier.weight(1f))
                PrimaryButton(confirmText, onClick = onConfirm, loading = dialog.working, loadingDescription = stringResource(Res.string.loading), modifier = Modifier.weight(1f))
            }
        } else {
            DialogButtons(confirmText, destructive, dialog.working, onDismiss, onConfirm)
        }
    }
    if (asSheet) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.ime).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content,
            )
        }
    } else {
        CenteredDialog(onDismiss, dialog.working, content = content)
    }
}

/** A dialog in the middle of the screen: 460dp wide on wide screens, with margins on phones. */
@Composable
private fun CenteredDialog(onDismiss: () -> Unit, working: Boolean, width: androidx.compose.ui.unit.Dp = 460.dp, content: @Composable ColumnScope.() -> Unit) {
    val wide = LocalWideLayout.current
    Dialog(onDismissRequest = { if (!working) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            modifier = if (wide) Modifier.width(width) else Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        ) {
            Column(modifier = Modifier.padding(if (wide) 28.dp else 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        }
    }
}

@Composable
private fun DialogTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
}

@Composable
private fun DialogBody(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** "Cancelar" and the confirmation, on the right. [destructive] uses the error container, as for "Abater". */
@Composable
private fun DialogButtons(confirmText: String, destructive: Boolean, working: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit, enabled: Boolean = true) {
    Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onDismiss, enabled = !working, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.action_cancel), style = MaterialTheme.typography.labelLarge)
        }
        Button(
            onClick = { if (!working) onConfirm() },
            enabled = enabled,
            shape = MaterialTheme.shapes.medium,
            colors = if (destructive) {
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)
            } else {
                ButtonDefaults.buttonColors()
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            if (working) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                Box(modifier = Modifier.width(8.dp))
            } else if (destructive) {
                Icon(FireBookIcons.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Box(modifier = Modifier.width(6.dp))
            }
            Text(confirmText, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private data class Choice(val id: String, val title: String, val subtitle: String)

/**
 * Choosing one item (an extinguisher to replace with, an installation to transfer to): a search field and a list
 * of options with radio buttons. Full screen on phones; a 620dp dialog on wide screens.
 */
@Composable
private fun ChoiceDialog(
    title: String,
    body: String,
    searchLabel: String,
    searchHint: String?,
    query: String,
    onQueryChanged: (String) -> Unit,
    loading: Boolean,
    loadError: LoadError?,
    emptyMessage: String?,
    options: List<Choice>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onRetry: () -> Unit,
    extraAction: Pair<String, () -> Unit>?,
    extraHint: String?,
    confirmText: String,
    dialog: StatusDialog,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val wide = LocalWideLayout.current
    val list: @Composable ColumnScope.() -> Unit = {
        when {
            loadError != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ErrorAlert(stringResource(if (loadError == LoadError.NO_CONNECTION) Res.string.customer_form_error_save else Res.string.extinguishers_error_load))
                LinkButton(stringResource(Res.string.action_retry), onClick = onRetry)
            }
            loading -> Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(modifier = Modifier.size(28.dp)) }
            options.isEmpty() && emptyMessage != null -> Text(emptyMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            else -> LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(options, key = { it.id }) { option -> ChoiceRow(option, selected = option.id == selectedId, enabled = !dialog.working) { onSelect(option.id) } }
            }
        }
    }
    val search: @Composable () -> Unit = {
        FireBookTextField(
            value = query,
            onValueChange = onQueryChanged,
            label = searchLabel,
            placeholder = searchHint,
            enabled = !dialog.working,
            leading = { Icon(FireBookIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
            minHeight = 56.dp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    val error: @Composable () -> Unit = { dialog.error?.let { ErrorAlert(stringResource(it.message()), icon = it.icon()) } }

    if (wide) {
        CenteredDialog(onDismiss, dialog.working, width = 620.dp) {
            DialogTitle(title)
            DialogBody(body)
            search()
            Column(modifier = Modifier.heightIn(max = 300.dp)) { list() }
            error()
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                extraAction?.let { (label, action) ->
                    TextButton(onClick = action, enabled = !dialog.working, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(FireBookIcons.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                Box(modifier = Modifier.weight(1f)) { DialogButtons(confirmText, destructive = false, working = dialog.working, onDismiss = onDismiss, onConfirm = onConfirm, enabled = selectedId != null) }
            }
        }
    } else {
        Dialog(onDismissRequest = { if (!dialog.working) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))) {
                    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 8.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss, enabled = !dialog.working) { Icon(FireBookIcons.Back, contentDescription = stringResource(Res.string.action_close)) }
                        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, modifier = Modifier.weight(1f).semantics { heading() })
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DialogBody(body)
                        search()
                        list()
                        extraAction?.let { (label, action) ->
                            SecondaryButton(label, onClick = action, enabled = !dialog.working, modifier = Modifier.fillMaxWidth())
                            extraHint?.let { DialogBody(it) }
                        }
                        error()
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).windowInsetsPadding(WindowInsets.navigationBars).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SecondaryButton(stringResource(Res.string.action_cancel), onClick = onDismiss, enabled = !dialog.working, modifier = Modifier.weight(1f))
                        PrimaryButton(
                            confirmText,
                            onClick = onConfirm,
                            enabled = selectedId != null,
                            loading = dialog.working,
                            loadingDescription = stringResource(Res.string.loading),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(choice: Choice, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .background(MaterialTheme.colorScheme.surface, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
            Text(choice.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
            if (choice.subtitle.isNotBlank()) Text(choice.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
