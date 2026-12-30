package com.kingpaging.qwelcome.ui.templates

import com.kingpaging.qwelcome.data.DEFAULT_TEMPLATE_ID
import com.kingpaging.qwelcome.data.MessageTemplate
import com.kingpaging.qwelcome.data.PLACEHOLDER_LABELS
import com.kingpaging.qwelcome.data.Template
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateLibrarySearchTest {
    private val names =
        PLACEHOLDER_LABELS.keys.associateWith { key ->
            when (key) {
                MessageTemplate.KEY_CUSTOMER_NAME -> "Nombre del cliente"
                MessageTemplate.KEY_SSID -> "Nombre de la red"
                else -> key
            }
        }
    private val defaultTemplate =
        Template(
            id = DEFAULT_TEMPLATE_ID,
            name = "Default Welcome",
            content = "Hello {{ customer_name }}, SSID: {{ ssid }}",
        )
    private val userTemplate =
        Template(id = "install", name = "Custom Template", content = "Hi {{ customer_name }}, your SSID is {{ ssid }}")

    @Test
    fun `filterAndOrderTemplates moves matching active template first and preserves remaining order`() {
        val templates =
            listOf(
                defaultTemplate,
                userTemplate,
                Template(id = "third", name = "Third", content = "Third message"),
            )

        val result =
            filterAndOrderTemplates(
                templates = templates,
                activeTemplateId = userTemplate.id,
                searchQuery = "",
                detailNames = names,
            )

        assertEquals(listOf(userTemplate, defaultTemplate, templates[2]), result)
    }

    @Test
    fun `filterAndOrderTemplates does not reinsert active template excluded by search`() {
        val result =
            filterAndOrderTemplates(
                templates = listOf(defaultTemplate, userTemplate),
                activeTemplateId = userTemplate.id,
                searchQuery = "Default",
                detailNames = names,
            )

        assertEquals(listOf(defaultTemplate), result)
    }

    @Test
    fun `filterAndOrderTemplates searches name and content but not tags ignoring case`() {
        val taggedTemplate = userTemplate.copy(tags = listOf("Residential"))
        val templates = listOf(defaultTemplate, taggedTemplate)

        assertEquals(
            listOf(taggedTemplate),
            filterAndOrderTemplates(templates, DEFAULT_TEMPLATE_ID, "CUSTOM TEMPLATE", names),
        )
        assertEquals(
            listOf(taggedTemplate),
            filterAndOrderTemplates(templates, DEFAULT_TEMPLATE_ID, "your ssid", names),
        )
        assertEquals(
            emptyList<Template>(),
            filterAndOrderTemplates(templates, DEFAULT_TEMPLATE_ID, "residential", names),
        )
    }

    @Test
    fun `filterAndOrderTemplates orders active then recent then stable`() {
        val neverUsed = userTemplate.copy(id = "never-used", name = "Never used")
        val older = userTemplate.copy(id = "older", name = "Older")
        val newer = userTemplate.copy(id = "newer", name = "Newer")

        val result =
            filterAndOrderTemplates(
                templates = listOf(neverUsed, older, defaultTemplate, newer),
                activeTemplateId = defaultTemplate.id,
                searchQuery = "",
                detailNames = names,
                templateLastUsedAt = mapOf(older.id to 100L, newer.id to 200L),
            )

        assertEquals(listOf(defaultTemplate, newer, older, neverUsed), result)
    }

    @Test
    fun `search matches the localized name shown on a card and continues to match its code`() {
        val networkTemplate = userTemplate.copy(content = "Connect to\n\n{{ssid}}.")
        val noNetworkDetail = defaultTemplate.copy(content = "Hello {{ customer_name }}.")
        val templates = listOf(noNetworkDetail, networkTemplate)

        for (query in listOf("  NOMBRE DE LA RED  ", "to Nombre de la red", "{{ssid}}", "{{ ssid }}")) {
            assertEquals(
                listOf(networkTemplate),
                filterAndOrderTemplates(templates, DEFAULT_TEMPLATE_ID, query, names),
            )
        }
    }

    @Test
    fun `each placeholder stays searchable through every keystroke with or without spaces`() {
        for (code in PLACEHOLDER_LABELS.keys) {
            val template = userTemplate.copy(content = "Use $code.")
            val compact = code.replace(" ", "")
            for (input in listOf(compact, code, compact.uppercase())) {
                for (length in 1..input.length) {
                    val query = input.take(length)
                    assertTrue("$query should match $code", template.matchesLibraryQuery(query, names))
                }
            }
        }
    }

    @Test
    fun `partial codes narrow results without ignoring surrounding words or a closing brace`() {
        val withAccount = userTemplate.copy(content = "Hello {{customer_name}}, use {{ ssid }} for {{account_number}}.")

        assertTrue(withAccount.matchesLibraryQuery("use {{ss", names))
        assertTrue(withAccount.matchesLibraryQuery("{{ssid}} for {{  acc", names))
        assertFalse(withAccount.matchesLibraryQuery("other {{ss", names))
        assertFalse(withAccount.matchesLibraryQuery("{{ss}", names))
        assertFalse(userTemplate.matchesLibraryQuery("{{acc", names))
    }

    @Test
    fun `saved template uses the same search rules as the list`() {
        val saved = userTemplate.copy(name = "New name", content = "Use {{ ssid }}.")

        assertTrue(saved.matchesLibraryQuery("Nombre de la red", names))
        assertFalse(saved.matchesLibraryQuery("Custom Template", names))
    }
}
