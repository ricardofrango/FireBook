package com.ricardofrango.firebook.presentation.users

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.presentation.common.joinedLabels
import com.ricardofrango.firebook.presentation.common.label
import com.ricardofrango.firebook.presentation.components.Chip
import com.ricardofrango.firebook.presentation.components.FireBookSelectField
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.IconBadge
import com.ricardofrango.firebook.presentation.components.InitialsAvatar
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
import com.ricardofrango.firebook.users.domain.ManagedUser
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.users_all_roles
import firebook.app.shared.generated.resources.users_clear_search
import firebook.app.shared.generated.resources.users_column_email
import firebook.app.shared.generated.resources.users_column_name
import firebook.app.shared.generated.resources.users_column_role
import firebook.app.shared.generated.resources.users_column_status
import firebook.app.shared.generated.resources.users_empty
import firebook.app.shared.generated.resources.users_error_load
import firebook.app.shared.generated.resources.users_new
import firebook.app.shared.generated.resources.users_no_results
import firebook.app.shared.generated.resources.users_no_results_filter
import firebook.app.shared.generated.resources.users_no_results_hint
import firebook.app.shared.generated.resources.users_role_filter
import firebook.app.shared.generated.resources.users_search
import firebook.app.shared.generated.resources.users_search_hint
import firebook.app.shared.generated.resources.users_status_active
import firebook.app.shared.generated.resources.users_status_inactive
import firebook.app.shared.generated.resources.users_temporary_password_tag
import firebook.app.shared.generated.resources.users_title
import org.jetbrains.compose.resources.stringResource

/** "Utilizadores", for administrators: the list of users, with search, a profile filter, and "Novo utilizador". */
@Composable
fun UsersScreen(viewModel: UsersViewModel, onCreate: () -> Unit, onEdit: (ManagedUser) -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    UsersContent(
        uiState = uiState,
        filter = filter,
        onQueryChanged = viewModel::onQueryChanged,
        onRoleFilterChanged = viewModel::onRoleFilterChanged,
        onRetry = { viewModel.load() },
        onCreate = onCreate,
        onEdit = onEdit,
    )
}

@Composable
fun UsersContent(
    uiState: UsersUiState,
    filter: UsersFilter,
    onQueryChanged: (String) -> Unit,
    onRoleFilterChanged: (Role?) -> Unit,
    onRetry: () -> Unit,
    onCreate: () -> Unit,
    onEdit: (ManagedUser) -> Unit,
) {
    val wide = LocalWideLayout.current
    val clearFilter = {
        onQueryChanged("")
        onRoleFilterChanged(null)
    }
    if (wide) {
        Column(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 48.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Title(wide = true, modifier = Modifier.weight(1f))
                PrimaryButton(stringResource(Res.string.users_new), onClick = onCreate, modifier = Modifier.widthIn(min = 200.dp))
            }
            if (uiState !is UsersUiState.Error) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    SearchField(filter.query, onQueryChanged, Modifier.width(360.dp))
                    RoleFilter(filter.role, onRoleFilterChanged, Modifier.width(280.dp))
                }
            }
            Body(uiState, filter, onRetry, clearFilter, onEdit, wide = true)
        }
    } else {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
                    Title(wide = false)
                }
                Column(
                    modifier = Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (uiState !is UsersUiState.Error) {
                        SearchField(filter.query, onQueryChanged, Modifier.fillMaxWidth())
                        RoleFilter(filter.role, onRoleFilterChanged, Modifier.fillMaxWidth())
                    }
                    Body(uiState, filter, onRetry, clearFilter, onEdit, wide = false)
                }
            }
            ExtendedFloatingActionButton(
                onClick = onCreate,
                icon = { Icon(FireBookIcons.Add, contentDescription = null, modifier = Modifier.size(20.dp)) },
                text = { Text(stringResource(Res.string.users_new), style = MaterialTheme.typography.titleMedium) },
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            )
        }
    }
}

@Composable
private fun Title(wide: Boolean, modifier: Modifier = Modifier) {
    Text(
        stringResource(Res.string.users_title),
        style = if (wide) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun SearchField(query: String, onQueryChanged: (String) -> Unit, modifier: Modifier) {
    FireBookTextField(
        value = query,
        onValueChange = onQueryChanged,
        label = stringResource(Res.string.users_search),
        placeholder = stringResource(Res.string.users_search_hint),
        leading = { Icon(FireBookIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
        minHeight = 56.dp,
        modifier = modifier,
    )
}

@Composable
private fun RoleFilter(role: Role?, onRoleFilterChanged: (Role?) -> Unit, modifier: Modifier) {
    val allRoles = stringResource(Res.string.users_all_roles)
    FireBookSelectField(
        label = stringResource(Res.string.users_role_filter),
        selected = role,
        options = listOf<Role?>(null) + Role.entries,
        optionLabel = { it?.let { option -> stringResource(option.label()) } ?: allRoles },
        onSelect = onRoleFilterChanged,
        placeholder = allRoles,
        height = 56.dp,
        modifier = modifier,
    )
}

@Composable
private fun ColumnScope.Body(
    uiState: UsersUiState,
    filter: UsersFilter,
    onRetry: () -> Unit,
    onClearFilter: () -> Unit,
    onEdit: (ManagedUser) -> Unit,
    wide: Boolean,
) {
    when (uiState) {
        UsersUiState.Loading -> if (wide) TableCard { repeat(4) { SkeletonTableRow() } } else repeat(3) { SkeletonListRow() }
        is UsersUiState.Error -> LoadError(uiState.error, onRetry, wide)
        is UsersUiState.Content -> when {
            !uiState.hasOtherUsers -> Message(FireBookIcons.Users, stringResource(Res.string.users_empty))
            uiState.users.isEmpty() -> Message(
                FireBookIcons.Search,
                if (filter.query.isBlank()) {
                    stringResource(Res.string.users_no_results_filter)
                } else {
                    stringResource(Res.string.users_no_results, filter.query.trim())
                },
                hint = stringResource(Res.string.users_no_results_hint),
                action = stringResource(Res.string.users_clear_search) to onClearFilter,
            )
            wide -> TableCard {
                LazyColumn {
                    items(uiState.users, key = { it.id }) { user -> UserTableRow(user, onClick = { onEdit(user) }) }
                }
            }
            // Bottom padding keeps the last row clear of the "Novo utilizador" button
            else -> LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp)) {
                items(uiState.users, key = { it.id }) { user -> UserListRow(user, onClick = { onEdit(user) }) }
            }
        }
    }
}

/** A user on phones: initials, name and status, email, profile, and the temporary password tag. */
@Composable
private fun UserListRow(user: ManagedUser, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InitialsAvatar(user.name, modifier = Modifier.alpha(if (user.active) 1f else 0.6f))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        user.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    StatusChip(user.active)
                }
                Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) {
                    Text(user.roles.joinedLabels(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (user.mustChangePassword) TemporaryPasswordTag()
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** A user on wide screens: one table row with name, email, profile, and status. */
@Composable
private fun UserTableRow(user: ManagedUser, onClick: () -> Unit) {
    val textColor = if (user.active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        TableRow {
            Row(modifier = Modifier.weight(NAME_WEIGHT), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InitialsAvatar(user.name, size = 36.dp, modifier = Modifier.alpha(if (user.active) 1f else 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(user.name, style = MaterialTheme.typography.titleMedium, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (user.mustChangePassword) TemporaryPasswordTag()
                }
            }
            Text(user.email, style = MaterialTheme.typography.bodyLarge, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(EMAIL_WEIGHT))
            Text(user.roles.joinedLabels(), style = MaterialTheme.typography.bodyLarge, color = textColor, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(ROLE_WEIGHT))
            Box(modifier = Modifier.weight(STATUS_WEIGHT)) { StatusChip(user.active) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ColumnScope.TableCard(rows: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .padding(1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HeaderCell(Res.string.users_column_name, NAME_WEIGHT)
            HeaderCell(Res.string.users_column_email, EMAIL_WEIGHT)
            HeaderCell(Res.string.users_column_role, ROLE_WEIGHT)
            HeaderCell(Res.string.users_column_status, STATUS_WEIGHT)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        rows()
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.HeaderCell(text: org.jetbrains.compose.resources.StringResource, weight: Float) {
    Text(stringResource(text), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(weight))
}

@Composable
private fun TableRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

@Composable
private fun SkeletonTableRow() {
    Column {
        TableRow {
            SkeletonBlock(16.dp, Modifier.weight(NAME_WEIGHT))
            SkeletonBlock(16.dp, Modifier.weight(EMAIL_WEIGHT))
            SkeletonBlock(16.dp, Modifier.weight(ROLE_WEIGHT))
            SkeletonBlock(24.dp, Modifier.weight(STATUS_WEIGHT))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SkeletonListRow() {
    Column {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SkeletonBlock(40.dp, Modifier.width(40.dp), shape = androidx.compose.foundation.shape.CircleShape)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(16.dp, Modifier.fillMaxWidth(0.55f))
                SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.8f))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun StatusChip(active: Boolean) {
    if (active) {
        Chip(stringResource(Res.string.users_status_active), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
    } else {
        Chip(stringResource(Res.string.users_status_inactive), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TemporaryPasswordTag() {
    Chip(
        stringResource(Res.string.users_temporary_password_tag),
        MaterialTheme.colorScheme.tertiaryContainer,
        MaterialTheme.colorScheme.onTertiaryContainer,
    )
}

/** Empty list or no search results: an icon, a message, and optionally a hint and an action. */
@Composable
private fun ColumnScope.Message(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String,
    hint: String? = null,
    action: Pair<String, () -> Unit>? = null,
) {
    Column(
        modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        action?.let { (label, onClick) ->
            TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text(label, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun ColumnScope.LoadError(error: UsersError, onRetry: () -> Unit, wide: Boolean) {
    Column(
        modifier = Modifier
            .then(if (wide) Modifier.widthIn(max = 560.dp) else Modifier.fillMaxWidth().weight(1f))
            .padding(horizontal = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(16.dp, if (wide) Alignment.Top else Alignment.CenterVertically),
    ) {
        IconBadge(
            if (error == UsersError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
        Text(stringResource(Res.string.users_error_load), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(
            stringResource(if (error == UsersError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrimaryButton(
            stringResource(Res.string.action_retry),
            onClick = onRetry,
            modifier = (if (wide) Modifier.widthIn(min = 200.dp) else Modifier.fillMaxWidth()).padding(top = 8.dp),
        )
    }
}

private const val NAME_WEIGHT = 2.2f
private const val EMAIL_WEIGHT = 2.4f
private const val ROLE_WEIGHT = 2.2f
private const val STATUS_WEIGHT = 1f

private val previewUsers = listOf(
    ManagedUser("1", "ana.mendes@alarmes24.pt", "Ana Mendes", setOf(Role.ADMINISTRATOR), active = true, mustChangePassword = false),
    ManagedUser("2", "bruno.carvalho@alarmes24.pt", "Bruno Carvalho", setOf(Role.MAINTENANCE_TECHNICIAN), active = true, mustChangePassword = false),
    ManagedUser("3", "carla.ribeiro@alarmes24.pt", "Carla Ribeiro", setOf(Role.COORDINATOR_TECHNICIAN), active = true, mustChangePassword = true),
    ManagedUser("4", "diogo.faria@alarmes24.pt", "Diogo Faria", setOf(Role.ADMINISTRATIVE), active = false, mustChangePassword = false),
)

@Preview
@Composable
private fun UsersListPreview() {
    FireBookTheme {
        UsersContent(UsersUiState.Content(previewUsers, hasOtherUsers = true), UsersFilter(), {}, {}, {}, {}, {})
    }
}

@Preview
@Composable
private fun UsersLoadingPreview() {
    FireBookTheme { UsersContent(UsersUiState.Loading, UsersFilter(), {}, {}, {}, {}, {}) }
}
