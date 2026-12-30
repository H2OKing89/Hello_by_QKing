package com.kingpaging.qwelcome.ui.export

data class ExportActions(
    val onBack: () -> Unit,
    val onShareRequested: () -> Unit,
    val onSaveToFileRequested: () -> Unit,
)
