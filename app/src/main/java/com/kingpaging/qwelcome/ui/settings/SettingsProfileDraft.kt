package com.kingpaging.qwelcome.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.kingpaging.qwelcome.data.ProfileEdits
import com.kingpaging.qwelcome.data.TechProfile

private const val PROFILE_FIELD_COUNT = 3

/** A restored draft keeps edited fields while untouched fields follow persisted changes. */
internal class SettingsProfileDraft(
    baseline: TechProfile,
    edited: TechProfile = baseline,
    private var nameEdited: Boolean = edited.name != baseline.name,
    private var titleEdited: Boolean = edited.title != baseline.title,
    private var departmentEdited: Boolean = edited.dept != baseline.dept,
    private var submitted: ProfileEdits? = null,
) {
    var baseline by mutableStateOf(baseline)
        private set
    private var profile by mutableStateOf(edited)

    var name: String
        get() = profile.name
        set(value) {
            nameEdited = true
            profile = profile.copy(name = value)
        }

    var title: String
        get() = profile.title
        set(value) {
            titleEdited = true
            profile = profile.copy(title = value)
        }

    var department: String
        get() = profile.dept
        set(value) {
            departmentEdited = true
            profile = profile.copy(dept = value)
        }

    fun toProfile(): TechProfile = profile

    private fun edits() =
        ProfileEdits(
            name = name.takeIf { nameEdited },
            title = title.takeIf { titleEdited },
            dept = department.takeIf { departmentEdited },
        )

    fun editsForSave(): ProfileEdits = edits().also { submitted = it }

    fun resetTo(profile: TechProfile) {
        submitted = null
        baseline = profile
        this.profile = profile
        nameEdited = false
        titleEdited = false
        departmentEdited = false
    }

    fun updatePersisted(profile: TechProfile) {
        if (baseline == profile) return
        if (this.profile == profile) {
            resetTo(profile)
            return
        }
        // More edits can arrive while a save is in flight. Retire only the ones that were saved.
        submitted?.let { saved ->
            if (saved.name == profile.name && name == profile.name) nameEdited = false
            if (saved.title == profile.title && title == profile.title) titleEdited = false
            if (saved.dept == profile.dept && department == profile.dept) departmentEdited = false
            submitted = null
        }
        this.profile = edits().applyTo(profile)
        baseline = profile
    }

    companion object {
        val Saver =
            listSaver<SettingsProfileDraft, String>(
                save = {
                    listOf(
                        it.baseline.name,
                        it.baseline.title,
                        it.baseline.dept,
                        it.name,
                        it.title,
                        it.department,
                        it.nameEdited.toString(),
                        it.titleEdited.toString(),
                        it.departmentEdited.toString(),
                        // Remember which lines are still awaiting confirmation without copying their text.
                        (it.submitted?.name == it.name).toString(),
                        (it.submitted?.title == it.title).toString(),
                        (it.submitted?.dept == it.department).toString(),
                    )
                },
                restore = {
                    val original = it.take(PROFILE_FIELD_COUNT)
                    val edited = it.drop(PROFILE_FIELD_COUNT)
                    val editedFields = it.drop(PROFILE_FIELD_COUNT * 2)
                    val pending = editedFields.drop(PROFILE_FIELD_COUNT)
                    SettingsProfileDraft(
                        baseline = TechProfile(original[0], original[1], original[2]),
                        edited = TechProfile(edited[0], edited[1], edited[2]),
                        nameEdited = editedFields[0].toBoolean(),
                        titleEdited = editedFields[1].toBoolean(),
                        departmentEdited = editedFields[2].toBoolean(),
                        submitted =
                            ProfileEdits(
                                name = edited[0].takeIf { pending.getOrNull(0).toBoolean() },
                                title = edited[1].takeIf { pending.getOrNull(1).toBoolean() },
                                dept = edited[2].takeIf { pending.getOrNull(2).toBoolean() },
                            ),
                    )
                },
            )
    }
}

@Composable
internal fun rememberSettingsProfileDraft(profile: TechProfile?): SettingsProfileDraft {
    val draft = rememberSaveable(saver = SettingsProfileDraft.Saver) { SettingsProfileDraft(profile ?: TechProfile()) }
    if (profile != null) SideEffect { draft.updatePersisted(profile) }
    return draft
}
