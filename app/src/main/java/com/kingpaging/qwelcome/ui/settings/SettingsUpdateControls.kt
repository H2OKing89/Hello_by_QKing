@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.HelloButton
import com.kingpaging.qwelcome.ui.components.HelloButtonStyle
import com.kingpaging.qwelcome.viewmodel.settings.UpdateState

/** The only button while an update is offered. It says what is loaded and how much. */
@Composable
internal fun UpdateDownloadAction(
    version: String,
    sizeBytes: Long,
    onDownload: () -> Unit,
) {
    HelloButton(onClick = onDownload, modifier = Modifier.fillMaxWidth()) {
        Icon(
            Icons.Filled.Download,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.action_download_update, version, formatBytes(sizeBytes)))
    }
}

@Composable
internal fun UpdateStatusText(
    @StringRes textRes: Int,
) {
    UpdateStatusText(stringResource(textRes))
}

@Composable
internal fun UpdateStatusText(
    text: String,
    isProblem: Boolean = false,
) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        // The title goes back to the offer, so TalkBack has to say the reason by itself.
        modifier = if (isProblem) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
    )
}

@Composable
internal fun UpdateReadyToInstall(onRetryInstall: () -> Unit) {
    HelloButton(
        onClick = onRetryInstall,
        modifier = Modifier.fillMaxWidth(),
        style = HelloButtonStyle.PRIMARY,
    ) {
        Text(stringResource(R.string.action_install_update))
    }
}

@Composable
internal fun UpdatePermissionRequired(
    onOpenInstallSettings: () -> Unit,
    onRetryInstall: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HelloButton(
            onClick = onOpenInstallSettings,
            modifier = Modifier.fillMaxWidth(),
            style = HelloButtonStyle.PRIMARY,
        ) {
            Text(stringResource(R.string.action_open_install_settings))
        }
        HelloButton(
            onClick = onRetryInstall,
            modifier = Modifier.fillMaxWidth(),
            style = HelloButtonStyle.SECONDARY,
        ) {
            Text(stringResource(R.string.action_retry_install))
        }
    }
}

@Composable
internal fun UpdateCheckForUpdateAction(
    updateState: UpdateState,
    onCheckForUpdate: () -> Unit,
) {
    HelloButton(
        onClick = onCheckForUpdate,
        modifier = Modifier.fillMaxWidth(),
        enabled = !isUpdateFlowBusy(updateState),
        style = HelloButtonStyle.SECONDARY,
    ) {
        Icon(
            Icons.Filled.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.action_check_updates))
    }
}

@Composable
internal fun ReleasePageAction(onOpenReleasePage: () -> Unit) {
    TextButton(
        onClick = onOpenReleasePage,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.action_open_release_page))
    }
}
