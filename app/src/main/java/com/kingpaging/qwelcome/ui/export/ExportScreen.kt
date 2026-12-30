@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.CenteredFormColumn
import com.kingpaging.qwelcome.ui.components.CyberpunkBackdrop
import com.kingpaging.qwelcome.ui.components.MessageHost
import com.kingpaging.qwelcome.ui.components.NeonButton
import com.kingpaging.qwelcome.ui.components.NeonButtonStyle
import com.kingpaging.qwelcome.ui.components.NeonPanel
import com.kingpaging.qwelcome.ui.components.NeonTopAppBar
import com.kingpaging.qwelcome.viewmodel.export.ExportUiState

@Composable
fun ExportScreen(
    uiState: ExportUiState,
    actions: ExportActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val title = stringResource(R.string.settings_backup_export_title)
    CyberpunkBackdrop(screenTitle = title) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { MessageHost(snackbarHostState) },
            topBar = {
                NeonTopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        IconButton(onClick = actions.onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.content_desc_back),
                            )
                        }
                    },
                )
            },
        ) { padding ->
            CenteredFormColumn(padding = padding) {
                NeonPanel {
                    BackupDetail(stringResource(R.string.export_included), stringResource(R.string.export_contents))
                    HorizontalDivider()
                    BackupDetail(stringResource(R.string.export_local), stringResource(R.string.export_local_settings))
                }
                Text(
                    stringResource(R.string.export_template_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                BackupActions(uiState, actions)
            }
        }
    }
}

@Composable
private fun BackupDetail(
    title: String,
    description: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BackupActions(
    uiState: ExportUiState,
    actions: ExportActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NeonButton(
            onClick = actions.onSaveToFileRequested,
            enabled = uiState == ExportUiState.IDLE,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (uiState == ExportUiState.SAVING) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_save_backup))
        }
        NeonButton(
            onClick = actions.onShareRequested,
            enabled = uiState == ExportUiState.IDLE,
            style = NeonButtonStyle.SECONDARY,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (uiState == ExportUiState.SHARING) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_share_backup))
        }
    }
}
