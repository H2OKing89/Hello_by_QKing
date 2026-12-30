package com.kingpaging.qwelcome.ui.settings

import androidx.compose.runtime.saveable.SaverScope
import com.kingpaging.qwelcome.data.ProfileEdits
import com.kingpaging.qwelcome.data.TechProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsProfileDraftTest {
    @Test
    fun `initial loading values cannot erase restored edits`() {
        val persisted = TechProfile("Technician", "Title", "Department")
        val draft = SettingsProfileDraft(persisted, persisted.copy(name = "Unsaved name"))

        draft.updatePersisted(TechProfile())
        draft.updatePersisted(persisted)

        assertEquals(persisted.copy(name = "Unsaved name"), draft.toProfile())
    }

    @Test
    fun `external changes update untouched fields and preserve edited fields`() {
        val persisted = TechProfile("Technician", "Title", "Department")
        val draft = SettingsProfileDraft(persisted)
        draft.title = "Unsaved title"

        draft.updatePersisted(TechProfile("Imported name", "Imported title", "Imported department"))

        assertEquals(TechProfile("Imported name", "Unsaved title", "Imported department"), draft.toProfile())
    }

    @Test
    fun `editing during save leaves only the newer edits pending`() {
        val original = TechProfile(title = "Technician", dept = "Example Fiber")
        val draft = SettingsProfileDraft(original)
        draft.name = "Jordan Example"
        assertEquals(ProfileEdits(name = "Jordan Example"), draft.editsForSave())
        draft.title = ""

        draft.updatePersisted(original.copy(name = "Jordan Example"))
        draft.updatePersisted(original)

        assertEquals(original.copy(title = ""), draft.toProfile())
        assertEquals(ProfileEdits(title = ""), draft.editsForSave())
    }

    @Test
    fun `restoring during a save keeps the new edit and releases the saved field`() {
        val original = TechProfile(title = "Technician")
        val draft = SettingsProfileDraft(original)
        draft.name = "Jordan Example"
        draft.editsForSave()
        draft.department = "Example Fiber"

        val restored = recreate(draft)
        restored.updatePersisted(original.copy(name = "Jordan Example"))

        assertEquals(ProfileEdits(dept = "Example Fiber"), restored.editsForSave())
    }

    @Test
    fun `a saved edit no longer hides a later change to the same field`() {
        val original = TechProfile(title = "Technician")
        val draft = SettingsProfileDraft(original)
        draft.name = "Jordan Example"
        draft.updatePersisted(draft.toProfile())

        draft.updatePersisted(original)

        assertEquals(original, draft.toProfile())
    }

    @Test
    fun `clearing a field before stored profile loads preserves the edit`() {
        val draft = SettingsProfileDraft(TechProfile())
        draft.name = "Temporary name"
        draft.name = ""

        draft.updatePersisted(TechProfile("Stored name", "Stored title", "Stored department"))

        assertEquals(TechProfile("", "Stored title", "Stored department"), draft.toProfile())
    }

    @Test
    fun `reset discards all edits and lets later persisted changes update every field`() {
        val original = TechProfile("Original name", "Original title", "Original department")
        val draft = SettingsProfileDraft(original)
        draft.name = "Unsaved name"
        draft.title = ""
        draft.department = "Unsaved department"
        val persisted = TechProfile("Saved name", "Saved title", "Saved department")

        draft.resetTo(persisted)

        assertEquals(persisted, draft.toProfile())
        val imported = TechProfile("Imported name", "Imported title", "Imported department")
        draft.updatePersisted(imported)

        assertEquals(imported, draft.toProfile())
    }

    @Test
    fun `saved draft preserves cleared fields after baseline changes`() {
        val persisted = TechProfile("Technician", "Title", "Department")
        val draft = SettingsProfileDraft(persisted)
        draft.title = ""
        draft.department = ""
        draft.updatePersisted(TechProfile())
        val restored = recreate(draft)

        restored.updatePersisted(persisted)

        assertEquals(TechProfile("Technician", "", ""), restored.toProfile())
    }

    private fun recreate(draft: SettingsProfileDraft): SettingsProfileDraft {
        val saverScope =
            object : SaverScope {
                override fun canBeSaved(value: Any): Boolean = true
            }
        val saved = with(SettingsProfileDraft.Saver) { saverScope.save(draft) }
        return requireNotNull(SettingsProfileDraft.Saver.restore(requireNotNull(saved)))
    }
}
