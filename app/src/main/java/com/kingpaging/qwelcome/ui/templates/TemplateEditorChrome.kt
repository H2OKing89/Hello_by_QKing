@file:OptIn(ExperimentalMaterial3Api::class)

package com.kingpaging.qwelcome.ui.templates

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.ui.components.topBarButtonColors

@Composable
internal fun TemplateEditorTopBar(
    isNew: Boolean,
    canSave: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
) {
    val saveLabel = stringResource(if (isNew) R.string.action_create else R.string.action_save)

    TemplateTopBar(
        title = stringResource(if (isNew) R.string.title_create_template else R.string.title_edit_template),
        maxLines = 2,
        onBack = onBack,
    ) {
        FilledTonalButton(
            onClick = onSave,
            enabled = canSave,
            colors = topBarButtonColors(),
            contentPadding = TemplateActionPadding,
            modifier = Modifier.padding(end = 8.dp).semantics { contentDescription = saveLabel },
        ) {
            Text(saveLabel)
        }
    }
}

internal val TemplateActionPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/** Size the title in the space left by Back and the primary action. */
@Composable
internal fun TemplateTopBar(
    title: String,
    maxLines: Int,
    onBack: () -> Unit,
    action: @Composable () -> Unit,
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
                maxLines = maxLines,
                lineHeight = 1.2.em,
                autoSize =
                    TextAutoSize.StepBased(
                        minFontSize = MaterialTheme.typography.titleSmall.fontSize,
                        maxFontSize = MaterialTheme.typography.titleLarge.fontSize,
                        stepSize = 2.sp,
                    ),
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.content_desc_back),
                )
            }
        },
        actions = { action() },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}
