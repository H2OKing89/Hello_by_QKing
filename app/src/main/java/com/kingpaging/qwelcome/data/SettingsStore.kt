package com.kingpaging.qwelcome.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import com.kingpaging.qwelcome.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.Instant

private const val TAG = "SettingsStore"

/**
 * ID for the built-in default template.
 */
const val DEFAULT_TEMPLATE_ID = "default"

/** Both parts of a customer message, read from the same version of the settings. */
internal class MessageSettings(
    val template: Template,
    val profile: TechProfile,
)

internal data class TemplatePickerSettings(
    val templates: List<Template>,
    val activeTemplateId: String,
)

data class TemplateSelectionChange(
    val selectedTemplateId: String,
    val selectedLastUsedAt: Long,
    val previousActiveTemplateId: String,
    val previousSelectedLastUsedAt: Long?,
)

enum class TemplateEditConflict { CHANGED, DELETED, UNVERIFIED }

internal fun Template?.editConflict(originalVersion: String?): TemplateEditConflict? =
    when {
        this == null -> TemplateEditConflict.DELETED
        originalVersion == null -> TemplateEditConflict.UNVERIFIED
        editVersion() != originalVersion -> TemplateEditConflict.CHANGED
        else -> null
    }

sealed interface TemplateSelectionResult {
    data class Selected(
        val template: Template,
        val change: TemplateSelectionChange,
    ) : TemplateSelectionResult

    data class AlreadyActive(
        val template: Template,
    ) : TemplateSelectionResult

    data class Blocked(
        val template: Template,
        val problems: TemplateProblems,
    ) : TemplateSelectionResult

    data class NotFound(
        val templateId: String,
    ) : TemplateSelectionResult
}

/**
 * Catches [IOException] on a [Flow] of [UserPreferences], logging the error and emitting a default instance.
 * Other exceptions are rethrown. Reduces duplication across DataStore flows.
 */
private fun Flow<UserPreferences>.catchIoException(errorMessage: String): Flow<UserPreferences> =
    catch { exception ->
        if (exception is IOException) {
            Log.e(TAG, "$errorMessage ${exception.javaClass.simpleName}")
            emit(UserPreferences.getDefaultInstance())
        } else {
            throw exception
        }
    }

private fun mergeTemplates(
    existingTemplates: List<TemplateProto>,
    templates: List<Template>,
): List<TemplateProto> {
    val mergedTemplates = existingTemplates.toMutableList()
    for (template in templates) {
        val existingIndex = mergedTemplates.indexOfFirst { it.id == template.id }
        if (existingIndex >= 0) {
            mergedTemplates[existingIndex] = template.toProto()
        } else {
            mergedTemplates.add(template.toProto())
        }
    }
    return mergedTemplates
}

internal fun Flow<UserPreferences>.readPrivacySettings(): Flow<PrivacySettings> =
    map { preferences ->
        PrivacySettings.fromProto(preferences.privacySettings)
    }.catch { exception ->
        if (exception is IOException) {
            Log.e(TAG, "Error reading privacy settings: ${exception.javaClass.simpleName}")
            emit(
                PrivacySettings(
                    screenCaptureProtectionEnabled = true,
                ),
            )
        } else {
            throw exception
        }
    }

/**
 * Manages app settings and template storage using Proto DataStore.
 */
class SettingsStore(
    private val context: Context,
    private val dataStore: DataStore<UserPreferences> = context.protoDataStore,
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
) {
    /** The default template that ships with the app */
    private val builtInDefaultTemplate: Template by lazy {
        Template(
            id = DEFAULT_TEMPLATE_ID,
            name = "Default",
            content = context.getString(R.string.welcome_template),
            sortOrder = Int.MIN_VALUE, // Pin built-in default at top
        )
    }

    /** Public accessor for the default template content */
    val defaultTemplateContent: String
        get() = builtInDefaultTemplate.content

    // ========== Privacy Settings ==========

    val privacySettingsFlow: Flow<PrivacySettings> = dataStore.data.readPrivacySettings()

    suspend fun updatePrivacySettings(transform: (PrivacySettings) -> PrivacySettings) {
        dataStore.updateData { preferences ->
            preferences
                .toBuilder()
                .setPrivacySettings(transform(PrivacySettings.fromProto(preferences.privacySettings)).toProto())
                .build()
        }
    }

    // ========== Appearance ==========

    val appearanceFlow: Flow<Appearance> =
        dataStore.data
            .catchIoException("Error reading the appearance.")
            .map { preferences -> Appearance.fromProto(preferences.appearance) }

    suspend fun updateAppearance(transform: (Appearance) -> Appearance) {
        dataStore.updateData { preferences ->
            preferences
                .toBuilder()
                .setAppearance(transform(Appearance.fromProto(preferences.appearance)).toProto())
                .build()
        }
    }

    // ========== Tech Profile ==========

    // An empty profile is a valid edit. A failed read must never become a draft that can be saved.
    val techProfileFlow: Flow<TechProfile> =
        dataStore.data.map { preferences -> TechProfile.fromProto(preferences.techProfile) }

    suspend fun saveTechProfile(profile: TechProfile) =
        updateTechProfile(ProfileEdits(profile.name, profile.title, profile.dept))

    suspend fun updateTechProfile(edits: ProfileEdits) {
        dataStore.updateData { preferences ->
            val updated = edits.applyTo(TechProfile.fromProto(preferences.techProfile))
            preferences
                .toBuilder()
                .setTechProfile(updated.toProto())
                .build()
        }
    }

    suspend fun getTechProfile(): TechProfile = techProfileFlow.first()

    // A failed read must stop export and restore review. An empty profile or library is a valid backup.
    suspend fun getRestorableSettings(): RestorableSettings = dataStore.data.first().toRestorableSettings()

    /** Never substitute the built-in message for a failed read. Only resolve the template we need. */
    internal suspend fun getMessageSettings(): MessageSettings {
        val prefs = dataStore.data.first()
        val id = prefs.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID }
        val template = prefs.findTemplate(id) ?: throw IOException("The selected template is missing.")
        return MessageSettings(template, TechProfile.fromProto(prefs.techProfile))
    }

    // ========== Templates ==========

    internal val templatePickerFlow: Flow<TemplatePickerSettings> =
        dataStore.data.map { prefs ->
            TemplatePickerSettings(prefs.allTemplates(), prefs.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID })
        }

    val userTemplatesFlow: Flow<List<Template>> =
        dataStore.data
            .catchIoException("Error reading user templates.")
            .map { prefs -> prefs.templatesList.map { Template.fromProto(it) } }

    val allTemplatesFlow: Flow<List<Template>> =
        userTemplatesFlow.map { userTemplates ->
            listOf(builtInDefaultTemplate) + userTemplates
        }

    val activeTemplateIdFlow: Flow<String> =
        dataStore.data
            .catchIoException("Error reading active template ID.")
            .map { prefs -> prefs.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID } }

    val templateLastUsedFlow: Flow<Map<String, Long>> =
        dataStore.data
            .catchIoException("Error reading template usage history.")
            .map { prefs -> prefs.templateLastUsedEpochMillisMap }

    val activeTemplateFlow: Flow<Template> =
        dataStore.data
            .catchIoException("Error reading active template.")
            .map { prefs ->
                val activeId = prefs.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID }
                if (activeId == DEFAULT_TEMPLATE_ID) {
                    builtInDefaultTemplate
                } else {
                    prefs.templatesList
                        .find { it.id == activeId }
                        ?.let { Template.fromProto(it) }
                        ?: builtInDefaultTemplate
                }
            }

    suspend fun getUserTemplates(): List<Template> = userTemplatesFlow.first()

    suspend fun getAllTemplates(): List<Template> = allTemplatesFlow.first()

    suspend fun getTemplate(id: String): Template? {
        if (id == DEFAULT_TEMPLATE_ID) return builtInDefaultTemplate
        // A failed reload must not look like a deletion to the editor.
        return dataStore.data.first().findTemplate(id)
    }

    suspend fun getActiveTemplateId(): String = activeTemplateIdFlow.first()

    suspend fun getActiveTemplate(): Template = activeTemplateFlow.first()

    suspend fun setActiveTemplate(templateId: String): TemplateSelectionResult {
        var selectionResult: TemplateSelectionResult? = null
        dataStore.updateData { preferences ->
            val template = preferences.findTemplate(templateId)
            val problems = template?.let { TemplateProblems.of(it.content) } ?: TemplateProblems()
            selectionResult =
                when {
                    template == null -> TemplateSelectionResult.NotFound(templateId)
                    !problems.isEmpty -> {
                        TemplateSelectionResult.Blocked(
                            template = template,
                            problems = problems,
                        )
                    }
                    preferences.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID } == templateId -> {
                        TemplateSelectionResult.AlreadyActive(template)
                    }
                    else -> {
                        val previousTimestamp = preferences.templateLastUsedEpochMillisMap[templateId]
                        val selectedAt =
                            nextTemplateUseTimestamp(
                                now = currentTimeMillis(),
                                existingTimestamps = preferences.templateLastUsedEpochMillisMap.values,
                            )
                        val change =
                            TemplateSelectionChange(
                                selectedTemplateId = templateId,
                                selectedLastUsedAt = selectedAt,
                                previousActiveTemplateId =
                                    preferences.activeTemplateId.ifEmpty {
                                        DEFAULT_TEMPLATE_ID
                                    },
                                previousSelectedLastUsedAt = previousTimestamp,
                            )
                        TemplateSelectionResult.Selected(template, change)
                    }
                }

            val selected =
                selectionResult as? TemplateSelectionResult.Selected
                    ?: return@updateData preferences
            preferences
                .toBuilder()
                .setActiveTemplateId(selected.template.id)
                .putTemplateLastUsedEpochMillis(
                    selected.template.id,
                    selected.change.selectedLastUsedAt,
                ).build()
        }
        return checkNotNull(selectionResult)
    }

    suspend fun undoTemplateSelection(change: TemplateSelectionChange): Boolean {
        var restoredPreferences: UserPreferences? = null
        val updatedPreferences =
            dataStore.updateData { preferences ->
                restoredPreferences = null
                val activeTemplateId = preferences.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID }
                val selectedLastUsedAt = preferences.templateLastUsedEpochMillisMap[change.selectedTemplateId]
                if (activeTemplateId != change.selectedTemplateId ||
                    selectedLastUsedAt != change.selectedLastUsedAt
                ) {
                    return@updateData preferences
                }

                val restoredActiveTemplateId =
                    preferences.resolveValidTemplateId(
                        change.previousActiveTemplateId,
                    )
                preferences
                    .toBuilder()
                    .setActiveTemplateId(restoredActiveTemplateId)
                    .apply {
                        val previousTimestamp = change.previousSelectedLastUsedAt
                        if (previousTimestamp == null) {
                            removeTemplateLastUsedEpochMillis(change.selectedTemplateId)
                        } else {
                            putTemplateLastUsedEpochMillis(change.selectedTemplateId, previousTimestamp)
                        }
                    }.build()
                    .also { restoredPreferences = it }
            }
        return updatedPreferences == restoredPreferences
    }

    /** Returns a conflict without writing, or null after committing the edit in its original position. */
    internal suspend fun saveTemplateEdit(
        id: String,
        originalVersion: String?,
        name: String,
        content: String,
    ): TemplateEditConflict? {
        var conflict: TemplateEditConflict? = null
        dataStore.updateData { preferences ->
            val index = preferences.templatesList.indexOfFirst { it.id == id }
            val current = preferences.templatesList.getOrNull(index)?.let { Template.fromProto(it) }
            conflict = current.editConflict(originalVersion)
            if (conflict != null || current == null) return@updateData preferences

            val edited =
                current.copy(
                    name = name.trimTemplateName(),
                    content = MessageTemplate.normalize(content),
                    modifiedAt = Instant.now().toString(),
                )
            TemplateStructureValidation.requireValidUserTemplates(listOf(edited))
            preferences.toBuilder().setTemplates(index, edited.toProto()).build()
        }
        return conflict
    }

    /** Save only the draft fields under a fresh ID. Choose a free name from the same library we append to. */
    internal suspend fun saveTemplateCopy(
        name: String,
        content: String,
    ): String {
        var savedId: String? = null
        dataStore.updateData { preferences ->
            val taken = preferences.templatesList.mapTo(mutableSetOf()) { TemplateText.nameKey(it.name) }
            taken += TemplateText.nameKey(builtInDefaultTemplate.name)
            val free = freeTemplateName(name, taken) { " ($it)" }
            val copy = Template.create(free, content)
            TemplateStructureValidation.requireValidUserTemplates(listOf(copy))
            savedId = copy.id
            preferences.toBuilder().addTemplates(copy.toProto()).build()
        }
        return checkNotNull(savedId)
    }

    /** An edited template keeps its place in the menu, a new one goes to the end. */
    suspend fun saveTemplate(template: Template) {
        saveTemplates(listOf(template))
    }

    suspend fun saveTemplates(templates: List<Template>) {
        TemplateStructureValidation.requireValidUserTemplates(templates)
        val validTemplates = templates
        if (validTemplates.isEmpty()) return

        dataStore.updateData { prefs ->
            prefs
                .toBuilder()
                .clearTemplates()
                .addAllTemplates(mergeTemplates(prefs.templatesList, validTemplates))
                .build()
        }
    }

    /**
     * Adds templates that somebody shared, already cleaned, in one transaction. Only templates change: the
     * message in use, the profile and every template that is not in [replace] stay as they are.
     */
    internal suspend fun addSharedTemplates(
        incoming: List<Template>,
        replace: Map<String, Template>,
    ): List<SharedOutcome> {
        var outcomes = emptyList<SharedOutcome>()
        dataStore.updateData { preferences ->
            val mine = listOf(builtInDefaultTemplate) + preferences.templatesList.map { Template.fromProto(it) }
            val inUseId = preferences.activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID }
            outcomes = planSharedTemplates(incoming, mine, inUseId, replace)
            val toStore = outcomes.mapNotNull { it.toStore }
            TemplateStructureValidation.requireValidUserTemplates(toStore)
            if (toStore.isEmpty()) return@updateData preferences
            preferences
                .toBuilder()
                .clearTemplates()
                .addAllTemplates(mergeTemplates(preferences.templatesList, toStore))
                .build()
        }
        return outcomes
    }

    /**
     * Applies all selected full-backup values in one DataStore transaction.
     * A null profile or active template ID leaves the corresponding stored value unchanged.
     *
     * @param isAsReviewed gets what is stored at this moment. When it says that this is no longer what the
     * review page was about, nothing is written and the result is false.
     */
    suspend fun restoreFullBackup(
        templates: List<Template>,
        techProfile: TechProfile?,
        activeTemplateId: String?,
        isAsReviewed: (RestorableSettings) -> Boolean = { true },
    ): Boolean {
        TemplateStructureValidation.requireValidUserTemplates(templates)
        val validTemplates = templates
        var isRestored = true
        dataStore.updateData { preferences ->
            isRestored = isAsReviewed(preferences.toRestorableSettings())
            if (!isRestored) return@updateData preferences

            val builder = preferences.toBuilder()

            if (validTemplates.isNotEmpty()) {
                builder.clearTemplates().addAllTemplates(
                    mergeTemplates(preferences.templatesList, validTemplates),
                )
            }

            if (techProfile != null) {
                builder.techProfile = techProfile.toProto()
            }

            if (activeTemplateId != null) {
                val updatedPreferences = builder.build()
                val requestedTemplateExists =
                    activeTemplateId == DEFAULT_TEMPLATE_ID ||
                        updatedPreferences.templatesList.any { it.id == activeTemplateId }
                if (requestedTemplateExists) {
                    builder.activeTemplateId = updatedPreferences.resolveValidTemplateId(activeTemplateId)
                }
            }

            builder.build()
        }
        return isRestored
    }

    suspend fun deleteTemplate(templateId: String) {
        require(templateId != DEFAULT_TEMPLATE_ID) { "Cannot delete the default template" }
        dataStore.updateData { prefs ->
            val builder = prefs.toBuilder()
            val newTemplates = prefs.templatesList.filterNot { it.id == templateId }
            builder.clearTemplates().addAllTemplates(newTemplates)
            builder.removeTemplateLastUsedEpochMillis(templateId)
            if (builder.activeTemplateId == templateId) {
                builder.activeTemplateId = DEFAULT_TEMPLATE_ID
            }
            builder.build()
        }
    }

    private fun UserPreferences.toRestorableSettings() =
        RestorableSettings(
            templates = allTemplates(),
            inUseId = activeTemplateId.ifEmpty { DEFAULT_TEMPLATE_ID },
            profile = TechProfile.fromProto(techProfile),
        )

    private fun UserPreferences.allTemplates(): List<Template> =
        listOf(builtInDefaultTemplate) + templatesList.map { Template.fromProto(it) }

    private fun UserPreferences.findTemplate(templateId: String): Template? =
        when (templateId) {
            DEFAULT_TEMPLATE_ID -> builtInDefaultTemplate
            else -> templatesList.firstOrNull { it.id == templateId }?.let { Template.fromProto(it) }
        }

    /** For Undo and backups. Broken details do not count here: sending checks them, and the message in use stays. */
    private fun UserPreferences.resolveValidTemplateId(templateId: String): String =
        findTemplate(templateId)
            ?.takeIf { it.canBeRestoredAsInUse() }
            ?.id
            ?: DEFAULT_TEMPLATE_ID
}

/** The review page of an import uses it too, so it names the message that is really in use afterwards. */
internal fun Template.canBeRestoredAsInUse(): Boolean = Template.hasRequiredPlaceholders(content)

internal fun nextTemplateUseTimestamp(
    now: Long,
    existingTimestamps: Collection<Long>,
): Long {
    val latestTimestamp = existingTimestamps.maxOrNull() ?: 0L
    return if (latestTimestamp == Long.MAX_VALUE) {
        Long.MAX_VALUE
    } else {
        maxOf(now, latestTimestamp + 1L)
    }
}
