package com.kingpaging.qwelcome.data

import android.content.Context
import androidx.datastore.core.DataStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

/** Make the edit race deterministic. A read still sees the old record when the write starts. */
class TemplateEditTransactionTest {
    private val original =
        Template(
            name = "Example",
            content = "Hello {{ customer_name }}, use {{ ssid }}.",
            tags = listOf("Install"),
            slug = "example",
            sortOrder = 4,
        )
    private val other = Template.create("Other", original.content)
    private val initial =
        UserPreferences
            .newBuilder()
            .addTemplates(original.toProto())
            .addTemplates(other.toProto())
            .setActiveTemplateId(original.id)
            .build()
    private val data = ChangingStore(initial)
    private val context = mockk<Context> { every { getString(any()) } returns original.content }
    private val settings = SettingsStore(context, data)

    @Test
    fun sameTimestampReplacementInsideWriteBlocksTheEdit() =
        runBlocking {
            val changed = original.copy(content = original.content + " Newer")
            val latest = initial.toBuilder().setTemplates(0, changed.toProto()).build()
            data.current = latest

            assertEquals(TemplateEditConflict.CHANGED, edit())
            assertSame(latest, data.current)
            assertEquals(0, data.reads)
        }

    @Test
    fun deletionInsideWriteDoesNotResurrectTheTemplate() =
        runBlocking {
            val latest =
                initial
                    .toBuilder()
                    .removeTemplates(0)
                    .setActiveTemplateId(other.id)
                    .build()
            data.current = latest
            assertEquals(TemplateEditConflict.DELETED, edit())
            assertSame(latest, data.current)
        }

    @Test
    fun onlyTheExactOriginalRecordCanBeEdited() =
        runBlocking {
            for (changed in listOf(original.copy(name = "Later"), original.copy(tags = listOf("New")))) {
                val latest = initial.toBuilder().setTemplates(0, changed.toProto()).build()
                data.current = latest
                assertEquals(TemplateEditConflict.CHANGED, edit())
                assertSame(latest, data.current)
            }
            data.current = initial
            assertEquals(
                TemplateEditConflict.UNVERIFIED,
                settings.saveTemplateEdit(original.id, null, "Old", original.content),
            )
            assertSame(initial, data.current)
        }

    @Test
    fun relevantFieldsAreNormalizedWhileOtherTemplateMetadataSelectionAndOrderSurvive() =
        runBlocking {
            val others = other.copy(name = "Updated")
            val latest =
                initial
                    .toBuilder()
                    .setTemplates(1, others.toProto())
                    .setActiveTemplateId(other.id)
                    .putTemplateLastUsedEpochMillis(other.id, 123L)
                    .build()
            data.current = latest

            assertNull(edit())
            val edited = Template.fromProto(data.current.templatesList.first())
            assertEquals(
                original.copy(
                    name = "Updated 🎉",
                    content = "Hi {{ customer_name }}, use {{ ssid }}.",
                    modifiedAt = edited.modifiedAt,
                ),
                edited,
            )
            assertEquals(latest.toBuilder().setTemplates(0, edited.toProto()).build(), data.current)
        }

    @Test
    fun copyUsesTheLatestNamesAndAppendsWithoutSelectingOrReplacingAnything() =
        runBlocking {
            val prefix = "🎉".repeat(MAX_TEMPLATE_NAME_LENGTH - 4)
            val name = prefix + "✨".repeat(4)
            val taken = other.copy(name = name)
            val takenAgain = Template.create("$prefix (2)", other.content)
            val latest =
                initial
                    .toBuilder()
                    .setTemplates(1, taken.toProto())
                    .addTemplates(takenAgain.toProto())
                    .build()
            data.current = latest

            val id = settings.saveTemplateCopy(name, "Hi {{customer_name}} {{ssid}}")
            val copy = Template.fromProto(data.current.templatesList.last())
            assertEquals(id, copy.id)
            assertNotEquals(original.id, copy.id)
            assertEquals("$prefix (3)", copy.name)
            assertEquals("Hi {{ customer_name }} {{ ssid }}", copy.content)
            assertEquals(latest.toBuilder().addTemplates(copy.toProto()).build(), data.current)
        }

    @Test
    fun failedReadIsDifferentFromADeletedTemplate() {
        data.failRead = true
        assertThrows(IOException::class.java) { runBlocking { settings.getTemplate(original.id) } }
    }

    private suspend fun edit(): TemplateEditConflict? =
        settings.saveTemplateEdit(
            original.id,
            original.editVersion(),
            " Updated 🎉 ",
            "Hi {{customer_name}}, use {{ssid}}.",
        )

    private class ChangingStore(
        before: UserPreferences,
    ) : DataStore<UserPreferences> {
        var current = before
        var reads = 0
        var failRead = false
        override val data =
            flow {
                reads++
                if (failRead) throw IOException("unavailable")
                emit(before)
            }

        override suspend fun updateData(transform: suspend (t: UserPreferences) -> UserPreferences): UserPreferences {
            current = transform(current)
            return current
        }
    }
}
