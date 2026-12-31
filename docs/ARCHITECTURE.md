# Architecture

Hello by QKing (called Q Welcome up to version 2.7.3) is an Android application for fiber technicians to prepare and send Wi-Fi welcome messages. It uses Kotlin, Jetpack Compose, Material 3, Proto DataStore, and Navigation Compose. The application has two Gradle modules:

- `:app` contains Android UI, ViewModels, data access, navigation, and Android integrations.
- `:proto` owns the `UserPreferences` schema and generated Proto types.

## Dependency Lifetimes

`QWelcomeApplication` owns the process-lifetime `AppContainer`. The container holds only dependencies built with the application context, so it cannot retain an Activity.

```mermaid
flowchart TD
    Application[QWelcomeApplication] --> Container[AppContainer]
    Container --> Store[SettingsStore]
    Container --> Resources[AndroidResourceProvider]
    Container --> Updater[GitHubAppUpdater]
    Container --> ImportExport[ImportExportRepository]
    Container --> Packages[PackageManager]

    Activity[MainActivity] --> ActivityFactory[AppViewModelProvider]
    Container -. supplies dependencies .-> ActivityFactory
    ActivityFactory --> ActivityViewModels[Activity-scoped shared ViewModels]

    NavGraph[AppNavGraph] --> DestinationFactory[AppViewModelProvider]
    Container -. supplies dependencies .-> DestinationFactory
    DestinationFactory --> DestinationViewModels[Destination-scoped feature ViewModels]
```

`AppViewModelProvider` is a stateless adapter from `AppContainer` to Android's `ViewModelProvider.Factory` API. `MainActivity` creates it and uses it to create these Activity-scoped ViewModels:

- `CustomerIntakeViewModel`
- `SettingsViewModel`
- `TemplateSelectionViewModel`

`CustomerIntakeViewModel` connects the form fields, lifecycle callbacks and one-shot UI events. Its helpers belong to that one ViewModel and have no application-wide state.

- [IntakeFormSession](../app/src/main/java/com/kingpaging/qwelcome/viewmodel/IntakeFormSession.kt) owns the form, its privacy timer and a single temporary Undo. Edits advance the revision that protects the current fields from delayed validation. Taps such as showing the password renew the deadline without changing that revision. Formatting the phone or acknowledging a privacy notice preserves the deadline.
- [IntakeFieldValidator](../app/src/main/java/com/kingpaging/qwelcome/viewmodel/IntakeFieldValidator.kt) supplies field errors while typing, after leaving a field, after restoration and when requesting a QR code. `CustomerMessageValidator` uses the same phone and Wi-Fi rules for the fields a message requires. It returns only errors and whether sending is allowed.
- [IntakeMessageActions](../app/src/main/java/com/kingpaging/qwelcome/viewmodel/IntakeMessageActions.kt) prepares Text and Share in a child scope of the ViewModel. Cancelling drafts leaves the privacy timer running. After a settings read succeeds or fails, the job checks cancellation, checks the deadline, then checks cancellation again because expiry cancels the job itself.

The session saves the form in the ViewModel's `SavedStateHandle` through `SavedIntakeForm` so it can come back after Android closes the app in the background. Android holds that copy in memory. Drafts, repeat-tap history and Undo stay out of saved state. These rules protect the customer:

- The form is always saved together with the time of the last activity (`recordUserActivity`). The 10-minute limit is checked when the ViewModel or the screen is created, at every start and resume, and by a timer while the app is in view, also beside another app in split screen. While the QR code is open the limit is 30 minutes, because a customer may still be scanning; closing it starts the normal 10 minutes. The timer only runs for customer details; Wi-Fi options left on an empty form are reset when the app is opened again after the limit.
- Android can stop the timer in the background, and no timer runs while the app is closed. Details past the limit are then removed when the app is opened again, before the form is drawn.
- New customer and the limit give the form new text fields (`formNumber`). A text field remembers what was typed in it, and Ctrl+Z would bring the previous customer back.
- The cursor moves on by itself after a paste (`fieldToFillAfter`), never while somebody types. A paste is recognized by what the keyboard hands over: the whole text at once, and not still being composed like a swiped word. The clipboard is not read. With a screen reader on, nothing moves.
- Saved values are overwritten, never removed. After a rotation AndroidX still holds the copy it saved before, and saves that copy again if the handle is empty. `CustomerIntakeSavedStateTest` covers this.

`AppNavGraph` creates its own factory for destination-scoped ViewModels:

- `TemplateEditorViewModel` receives the navigation back-stack entry's `SavedStateHandle` to restore the selected template or `NEW_TEMPLATE_ID` creation sentinel.
- The editor returns the saved template ID and creation flag through the `savedStateHandle` of the screen that opened it. The library and intake each consume their own `SavedTemplate` result once. A copy counts as a new template.
- Intake offers "Fix" when an editable template blocks selection, Text or Share. It opens `Routes.TemplateEditor` with the rejected ID. Saving returns to the same form within its privacy limit. A different template becomes active only after "Use now". Text and Share always require a fresh tap.
- `IntakeTemplateMessages` cancels old template actions when the selection changes, the form clears or intake pauses. While Undo or the privacy notice has priority, template feedback uses a toast and leaves no action queued.
- A repair can return before the picker catches up. The confirmation waits for a usable row with the saved ID, including when that ID still points at the old broken template. A read error ends the wait.
- Templates may carry tags from older versions. No screen shows them. Saving a template and a full backup keep them; sharing leaves them out.
- `TemplateListViewModel` keeps library state while the editor is above its back-stack entry. After the library is popped or the process is recreated, persisted templates reload from `SettingsStore` while transient search and tag filters start fresh.
- `AddTemplatesViewModel` has no `SavedStateHandle`, because AndroidX would fill it from the request of another app. After process loss its page closes instead of reading the clipboard again.
- `ImportViewModel` and `ExportViewModel` start fresh when their routes reopen or the process is recreated. Pending files and import choices belong to their destination.
- The navigation handles Back itself and shows the screen below while the finger swipes. Add a `BackHandler` only for something Back must do instead, such as asking about unsaved changes, and keep it disabled the rest of the time: an enabled one hides the screen below.
- Every screen gives `HelloBackdrop` its `screenTitle`, which TalkBack reads when the screen opens.
- Import and Export picker effects replay only until their route handles them. The route clears each replayed effect in `finally`, preventing lifecycle STOP/START transitions from launching the same external picker twice.

Use `applicationContext` for process-scoped dependencies and callback work that can outlive its callback. `MainActivity` retains its Activity context for UI operations.

## UI, State, and Events

The application uses MVVM and explicit Route/Screen boundaries:

```mermaid
flowchart LR
    Screen[Stateless Screen] -->|callback| Route[Route composable]
    Route -->|user action| ViewModel
    ViewModel -->|StateFlow UI state| Route
    Route -->|state and callbacks| Screen
    ViewModel -->|SharedFlow one-shot effect| Route
    Route -->|navigation, snackbar, intent| Android[Android or Navigation API]
```

- Screens render plain UI state and callbacks. They do not obtain ViewModels themselves.
- Routes obtain shared Activity-scoped ViewModels through `CompositionLocal`s or receive destination-scoped ViewModels directly from `AppNavGraph`, then collect state with `collectAsStateWithLifecycle()` and handle one-shot effects.
- `MainActivity` provides the shared `CustomerIntakeViewModel`, `SettingsViewModel`, `TemplateSelectionViewModel`, and `Navigator` through `CompositionLocalProvider`.
- Settings and intake read the same `TemplateSelectionViewModel` state. During loading, a read failure or a missing selection, Settings gives general guidance without naming a template. The profile screen checks `TemplateProblems.of` and `MessageTemplate.usesPlaceholder` against the selected message. Its draft preview uses the same `MessageTemplate.buildTechSignature` formatter as Text and Share. Saving a profile leaves templates and their selection alone.
- `TemplateListRoute`, `TemplateEditorRoute`, `ImportRoute`, and `ExportRoute` receive destination-scoped ViewModels directly from the navigation graph.
- Persistent UI state belongs in a `StateFlow`. Transient actions such as snackbars and external intents use feature-specific `SharedFlow` effects.

Navigation routes are type-safe Kotlin serialization types in `navigation/Routes.kt`. `Routes.TemplateEditor(templateId)` carries editor identity in the route, rather than storing it in the template-list state.

## Persistence and Import/Export

`SettingsStore` is the single wrapper around the `user_preferences.pb` Proto DataStore document. The schema in `proto/src/main/proto/user_preferences.proto` contains privacy settings, theme and light or dark mode, technician profile, user templates, active-template selection, and template recency data.

Text and Share read the selected template and technician profile together through `getMessageSettings()`. Full backup export and restore review each read the library, selection and profile together through `getRestorableSettings()`. Each call uses one DataStore value. A failed read stops that action and lets the technician try again. Keep the defaults used by display flows out of these reads. Empty settings are valid and select the built-in template. A missing selected template blocks the message. A failed privacy read still turns on screen capture protection.

The intake template picker observes its list and selection from one DataStore value. If the read fails, the picker offers to reload. The intake route checks the freshly read template against the one shown when the technician tapped Text or Share. If the selection, name or message differs, the technician checks the picker and taps again.

The Settings profile distinguishes loading, failed reads and successful reads, including a deliberately empty profile. Only a successful read updates the draft's baseline. During a read failure the editor keeps the draft and replaces Save with Reload profile. A retry refreshes untouched fields, preserves edits and also restarts the template picker if it failed. Saving still requires a separate tap.

`SettingsStore.updateTechProfile()` applies `ProfileEdits` to the latest profile inside the DataStore transaction. An omitted line stays as stored, and an empty string clears a line. A change to an untouched field therefore survives even if it arrives between reload and Save.

Theme and mode are read before the first picture of a window: startup puts them into `QWelcomeApplication.appearance`, and `ThemedWindow` holds the picture until it has been built with them, for one second at most. It does not wait after a failed start: the page about damaged settings appears at once, in Lavender. `ThemedWindow` also gives the phone's bars and the window background the right colors. From Android 12 on, Android is told the mode, so the splash screen fits. That starts the window again, like a change of the phone's own mode.

`StartupCoordinator` gates feature ViewModels until the first persistence read succeeds. If it fails, a recovery screen offers to try again. Only when the content of the file is damaged (`CorruptionException`), it also offers, with a confirmation, to start with default settings: the damaged file stays beside the new one as `user_preferences.damaged.pb`, and screen capture protection is on. `UserPreferencesSerializer` reads all bytes before it parses them, so a failed read of a healthy file never counts as damage.

Template rules are enforced at the data boundary:

- The built-in template has the stable ID `default` and cannot be edited or deleted as a user template.
- New-template navigation uses the UI-only sentinel `__new__`.
- The editor, shared templates and copies limit names to 50 Unicode code points. `takeCodePoints()` keeps spaces while typing and never splits a surrogate pair. `trimTemplateName()` removes outer spaces when saving or sharing. A copy's suffix counts toward the same limit.
- `TemplateStructureValidation` rejects blank and reserved IDs, duplicate IDs within a batch, and blank names/content before import or persistence.
- `TemplateProblems.of(content)` is the one check for missing details, slips such as `{{ pasword }}`, customer details inside a web link, and the title of a shared template inside a message. It runs in the editor, on the cards, when a template is chosen or shared, on import, and before Text and Share. Undo and a restored backup keep a template with a slip in use, so the check before sending must stay.

### Editing templates

`SavedTemplateDraft` keeps the edited name and message together in the editor’s `SavedStateHandle`. The original version is a SHA-256 digest of the mapped template proto, including the ID and metadata. Imports can retain an old timestamp while changing the message. The digest adds no field to settings or backup files. A pristine editor can refresh on recreation. A restored draft keeps its original version, including a missing version from an older app.

`SettingsStore.saveTemplateEdit()` checks that version and writes the edit in one DataStore update. A changed, deleted or unverified original leaves the library untouched and the draft open. Other records, recency and selection can change independently. Save as a copy chooses a free name for the draft and appends a new template with a new ID in one update. The original’s hidden metadata stays with the original. Only an explicit Reload that successfully reads the template discards the draft and replaces the text field, including its Undo history. A failed read allows retry. A deleted template cannot be reloaded.

### Import and backup

`ImportExportRepository` coordinates JSON export, validation, conflict resolution, and persistence through focused services on an injectable computation dispatcher. Full backups may contain zero custom templates, and import confirmation displays compatibility and content warnings. Full-backup imports call `SettingsStore.restoreFullBackup()`, which writes templates, technician profile, and active-template selection in one `DataStore.updateData` transaction.

Settings and `SharedTemplateReader` use `extractExportJson()` after their input size checks. It treats nonbreaking spaces outside quoted strings as JSON whitespace and leaves quoted text intact. A plain chat message still goes through `TemplateText` with its original spacing.

`BackupReview` compares template IDs to detect a change in the message in use. The transaction checks that review again before writing. The completion page and toast share one `ImportSummary` from the confirmed review and the write result. With no custom templates and a blank profile, they name the new selection or say that nothing changed. No second settings read is needed.

Save and Share each request a fresh backup. `ExportViewModel` accepts one action at a time. Save keeps the snapshot in memory while Android chooses the destination, including through rotation. Cancellation discards it. A file result after process loss cannot write a replacement snapshot. The output stream truncates the previous file and must close successfully before the app confirms the save. Share prepares a separate file and hands it to the chooser once. Privacy and appearance settings stay on the phone.

### Shared templates

A template leaves as text (`TemplateText`) or as a template pack file. **The text format is a promise:** such messages stay in chats for years, so never change its first or last line, and keep an entry "Paste a template" in something called "Template" on the form.

`ShareTemplatesSheet` opens with the tapped template first. The sheet gets the full custom library even when the library screen is filtered. With more than five choices it uses the same `matchesLibraryQuery` matcher and its own query. Checked IDs survive filtering. The template preview is read-only. The library holds the sheet’s saveable state across recreation until dismissal. The count and actions stay below the list when there is room for three rows. In a shorter window the count stays above the scrolling choices and the actions follow the last row.

The sheet stops automatic scrolling above the top of the list when the keyboard closes. Otherwise the pinned search field can pull the whole sheet down. The field still scrolls its own text, and a deliberate drag still dismisses the sheet.

The sheet counts only available templates that pass `TemplateProblems.of`. `TemplateListViewModel` reads them again before preparing a share and stops if any requested ID is missing. File order follows the saved library. Text needs exactly one choice.

Everything that comes in goes through `SharedTemplateReader` (cleans the text, makes new IDs for foreign ones, refuses more than 1 MB, 200 templates or 10,000 characters in one) and `planSharedTemplates` (new, changed or already there). The review page and `SettingsStore.addSharedTemplates()` use the same plan, so the page shows what is written. Nothing is replaced unless it was chosen, and only templates come in: never a profile or the message in use.

There are four ways in, all with `AddTemplatesScreen`: Paste a template and Open a template file (`AddTemplatesRoute`), Import in Settings, and a tap on a `.json` file in another app (`OpenTemplateFileActivity`). That activity is exported, so it uses nothing of the request but a `content:` address and has its own task, which keeps the form untouched. The clipboard is read once, after a tap. Shared files lie in `cache/shared_files`; those older than 24 hours go at the next start or share.

When a decoded backup has no custom templates, `SharedTemplateReader` returns `BackupWithoutTemplates` without retaining any profile fields. The template screen explains how to use Settings → Backup & restore → Import a file. Only that import flow reviews the profile and message selection and asks for confirmation before restoring them.

Each message action captures one form snapshot for validation, generation, and the SMS recipient before the coroutine starts. Later edits leave that snapshot intact. New customer and the privacy timeout cancel all pending Text and Share actions. Undo restores only the form. A successful launch suppresses repeats of that action for two seconds using the form revision and template text. QR eligibility always evaluates the shared Wi-Fi validators, even for a template that omits the password.

### Leaving a visit and handing off a sign

Leaving the intake destination, pausing the activity, losing window focus or switching to another split-screen pane cancels any Text or Share action still being prepared. In-app navigation cancels at the destination change so a draft cannot open while the intake screen is fading out. A rotation also cancels the pending action as Android pauses the old activity. The form stays available within its existing privacy limit, and a fresh tap starts a new draft.

Android can show a live window in Recents while the activity is still resumed. [IntakePrivacy](../app/src/main/java/com/kingpaging/qwelcome/ui/IntakePrivacy.kt) covers the filled form and the QR window when focus leaves Hello and screen capture protection is on. The cover hides drawing and accessibility content while keeping the fields mounted. The template picker, security menu and QR sheet each register a window while open and cover their own content when Hello loses focus. This protects the choices and check marks drawn above the form. The same switch controls the activity’s Recents snapshots and secure window flag. Focus changes never renew the visit. If the form expires in the other pane, the privacy notice waits for focus.

The QR chooser opens in a separate task excluded from Recents. Only its outer intent gets the task flags. The image still has a read-only grant. Preparing a share stops on focus loss, and the sheet checks focus and the visit again before opening the chooser. If canceled or unable to open the chooser, the image service discards that attempt’s file. An explicit gallery save continues as before.

Android owns the print window. [WifiQrPrintDocumentAdapter](../app/src/main/java/com/kingpaging/qwelcome/ui/components/WifiQrPrintDocumentAdapter.kt) uses [Android’s preview flag](https://developer.android.com/reference/android/print/PrintDocumentAdapter#EXTRA_PRINT_PREVIEW) to draw a generic page for preview. A missing flag fails the layout. The document name stays generic. Changing between preview and final output requests a fresh page even on the same paper. Only final output reads the sign, after checking the original form number, open sheet and privacy deadline. Once Android receives a final file, Hello cannot recall it.

Save PDF opens Android’s document picker directly. After a long pause in the print window, [Android can freeze the cached app](https://source.android.com/docs/core/perf/cached-apps-freezer) while the print service still needs another page. The document picker returns control to Hello before it writes. Its launch request contains only the PDF type and a generic filename. The QR sheet retains a single pending sign in memory across rotation. Cancellation, process loss, a different sign or an expired visit cannot authorize a write. Only a user-selected content URI is accepted. The direct save and printing share [one PDF renderer](../app/src/main/java/com/kingpaging/qwelcome/data/WifiQrPdf.kt). No background service, temporary PDF or persisted URI grant is needed.

Keep customer and network details out of diagnostic strings. Android exceptions can quote an entire intent or Wi-Fi payload. Log only the operation and exception type when preparing a message, opening another app or producing a QR sign.

`QrCodeBottomSheet` validates one `WifiQrImageRequest` for the phone, image save, share, PDF save and print actions. The phone draws the pattern at whole-pixel sizes with the same four-module margin as the sign. It measures the heading, native Wi-Fi text and buttons before sizing the code. The sheet scrolls when space is short. Changing the payload drops the previous painter immediately. Open networks omit any retained password. The image has a short accessibility label and each credential is read from its own text field.

`QrCodeImageService` owns bitmap lifetimes, gallery output, and immutable shared QR files. Shared QR pictures older than 24 hours are deleted when the app starts or the next one is shared, so one can stay longer if the app is not opened. The updater stores pending download metadata atomically outside Android backup, re-verifies restored downloads, and retains the verified APK when the installer is cancelled.

The existing JUnit4, MockK, coroutine, and Compose instrumentation stack is retained. GitLab runs the screen tests of `sharedTest` with Robolectric. It compiles the device tests but does not run them, see [Device Tests](TROUBLESHOOTING.md#device-tests). Debug and smoke builds use their own application IDs, so they install beside the release app. A debug-signed `smoke` build type inherits release R8/resource shrinking; `-PtestBuildType=smoke` selects its instrumentation target. Smoke tests exercise typed routes and real Proto/JSON backup restoration; QR tests decode actual generated PNGs using a test-only decoder.

## Left Out on Purpose

Decided by the owner. Do not report these as faults, and ask before changing one.

| Limit | Reason |
| --- | --- |
| The message is not shown before sending | The messages app opens with the text in it, and that is where it is read |
| No warning about the length of a message | It goes out as RCS, where length does not matter |
| The account number has its own field and is part of the built-in message | The owner needs it there |
| No sideways layout | Nobody uses the phone that way |
| English and US phone numbers only | That is where the app is used |
| No crash reports and no usage data | Nobody would read them, and customer details stay out of other hands |
| No cloud and no account | Backups are files, and the owner of the phone decides where they go |
| The app does not look for updates by itself | It goes online only after a tap |
| Android's own backup keeps nothing | Nobody has tried a restore yet. The app has its own backup file |
| Android 10 is the oldest version | The owner's choice of December 2026. Each older version needs code and tests of its own |

## Adding a Feature

1. Put persistence and business rules in `data/` or a focused collaborator, not in a composable.
2. Create a feature ViewModel with explicit `StateFlow` UI state and feature-specific one-shot effects where needed.
3. Add a Route composable to collect the ViewModel state and a stateless Screen composable to render it.
4. Add a serializable route in `navigation/Routes.kt` and wire it in `AppNavGraph` when the feature needs a destination.
5. Add process-scoped dependencies to `AppContainer` only when they are application-context-safe and shared. Keep `AppViewModelProvider` stateless.
6. Add or update unit tests for data and ViewModel behavior, then Compose tests for stable screen interactions.
7. Run the focused Gradle task first, then both lines under "Before You Finish" in [CLAUDE.md](../CLAUDE.md).

## Useful Entry Points

- [QWelcomeApplication](../app/src/main/java/com/kingpaging/qwelcome/QWelcomeApplication.kt) initializes process-wide behavior.
- [AppContainer](../app/src/main/java/com/kingpaging/qwelcome/di/AppContainer.kt) defines process dependencies.
- [MainActivity](../app/src/main/java/com/kingpaging/qwelcome/MainActivity.kt) owns the shared Activity-scoped ViewModels and CompositionLocals.
- [AppNavGraph](../app/src/main/java/com/kingpaging/qwelcome/navigation/AppNavGraph.kt) owns navigation and destination-scoped feature ViewModels.
- [SettingsStore](../app/src/main/java/com/kingpaging/qwelcome/data/SettingsStore.kt) owns persistence operations.
