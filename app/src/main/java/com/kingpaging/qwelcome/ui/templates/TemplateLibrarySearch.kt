package com.kingpaging.qwelcome.ui.templates

import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.data.Template

internal fun filterAndOrderTemplates(
    templates: List<Template>,
    activeTemplateId: String,
    searchQuery: String,
    detailNames: Map<String, String>,
    templateLastUsedAt: Map<String, Long> = emptyMap(),
): List<Template> =
    templates
        .filter { it.matchesLibraryQuery(searchQuery, detailNames) }
        .withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<Template>> { it.value.id == activeTemplateId }
                .thenByDescending { templateLastUsedAt[it.value.id] ?: Long.MIN_VALUE }
                .thenBy { it.index },
        ).map { it.value }

internal fun Template.matchesLibraryQuery(
    searchQuery: String,
    detailNames: Map<String, String>,
): Boolean {
    val query = searchQuery.trim()
    val matchesSource =
        query.isEmpty() ||
            name.contains(query, ignoreCase = true) ||
            content.contains(query, ignoreCase = true)
    if (matchesSource) return true

    val matchesPlaceholder =
        "{{" in query &&
            MessageTemplate.normalize(content).contains(normalizePlaceholderQuery(query), ignoreCase = true)
    return matchesPlaceholder || readableTemplatePreviewText(content, detailNames).contains(query, ignoreCase = true)
}

private fun normalizePlaceholderQuery(query: String): String {
    // The parser needs a complete code. Remove the added braces and padding afterwards
    // so "{{ss" matches a prefix and "{{ssid}" keeps the closing brace already typed.
    return MessageTemplate.normalize(query + "}}").removeSuffix("}}").trimEnd()
}
