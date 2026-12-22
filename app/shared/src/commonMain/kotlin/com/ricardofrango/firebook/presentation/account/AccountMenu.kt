package com.ricardofrango.firebook.presentation.account

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.presentation.components.InitialsAvatar
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.account_title
import org.jetbrains.compose.resources.stringResource

/**
 * The user's initials, opening "A minha conta" ([onOpenAccount]). In the toolbar on phones and at the bottom of the rail
 * on wide screens.
 */
@Composable
fun AccountButton(user: AuthUser?, onOpenAccount: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(Res.string.account_title)
    IconButton(onClick = onOpenAccount, enabled = user != null, modifier = modifier.semantics { contentDescription = description }) {
        if (user != null) {
            InitialsAvatar(
                user.name,
                size = 36.dp,
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            Icon(FireBookIcons.Users, contentDescription = null)
        }
    }
}
