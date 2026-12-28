# Soundboard Decisions

Why this app is built the way it is. Each entry is a decision that was
genuinely open at the time, with the reasoning that closed it — not a
description of the code. Add to it when you make a call a future reader would
otherwise have to reverse-engineer.

## Native Android, Not A Web/Service Stack

This repo was generated from the 508.dev devkit, which is tailored to web
projects (Bun/TypeScript, Python, Ruby, Docker Compose). None of that survives
here. The product is a single-user, offline, local-audio app: there is no
server, no account, no network call at all. A native Android app is the whole
product surface.

The devkit's durable hygiene (agent instructions, docs shape, CI conventions,
Renovate policy, GitHub templates) was kept and adapted; its stack packs were
deleted. `MANIFEST.md` records the original inventory in case a backend is ever
added.

## Conventions Follow `emotion-tracker`

A sibling app under the same co-op umbrella — `emotion-tracker` — already
converted this devkit to Android. Rather than re-derive the toolchain, this repo
matches it deliberately: same AGP/Gradle/Kotlin pins, same `dev.co508.*`
namespace, same single-`:app`-module layout, same ktlint setup, same
`scripts/*.sh` → `./gradlew` wrappers, same GPL-3/F-Droid posture.

Divergences from the sibling are listed below with reasons ("DataStore Over
Room", the `androidx.media3` dependency). Anything not listed should match; if
you find yourself differing for no reason, prefer the sibling's choice.

## Jetpack Compose Over Views

The UI is a scrolling list of cards, a FAB, three modals, and a drawer over two
static pages. That is squarely Compose's strong case, it is what the sibling app
uses, and it keeps
the custom volume dial (`ui/components/VolumeDial.kt`) as ~100 lines of `Canvas`
plus two gesture detectors rather than a custom `View` subclass.

## Media3 ExoPlayer, One Player Per Sound

The product requirement is *N* sounds looping simultaneously, each with its own
volume, each independently startable and stoppable. Options considered:

- **`SoundPool`** — built for exactly this shape (many simultaneous streams,
  per-stream volume and looping) but decodes into memory and caps a sample
  around 1 MB compressed. Ambient loops are minutes long. Rejected.
- **`MediaPlayer`** — free, in-framework, has `setLooping` and `setVolume`.
  But looping a compressed format (MP3/AAC) leaves an audible gap at the loop
  point, because the decoder is torn down and re-primed. For an app whose main
  use is a continuous soundscape, that gap is the one defect users would
  actually notice. Rejected.
- **Media3 ExoPlayer, one instance per sound** — gapless via
  `REPEAT_MODE_ONE`, per-player `volume`, robust `content://` handling.
  Chosen. Costs ~1–2 MB of APK and one player object per *playing* sound.

Players are created lazily on first play and retained while paused (so resume
is instant). They are released when the sound leaves the board or playback
is explicitly stopped.

**Not `MediaSessionService`.** A `MediaSession` maps 1:1 to a single `Player`,
and this app has *N*. Trying to expose a mixer through one session means
inventing a fake aggregate player. The app uses a plain foreground `Service`
with its own notification instead, and gives up system transport-control
integration (Bluetooth buttons, lock-screen scrubber) — which do not have a
sensible meaning for a mix anyway. Revisit only if a "master transport" concept
is added to the product.

## Engine In Application, Service For Lifetime Only

`SoundboardEngine` is owned by `SoundboardApp` (the `Application`), not by
`PlaybackService`. The service maintains foreground lifetime and notification
state and requests engine cleanup on task removal or the notification's
Stop All action. It never owns players.

The alternative — players inside the service, UI bound to it — puts an
asynchronous `bindService` handshake between a tap and a sound, and forces every
UI action to handle "not bound yet". Since the engine has to outlive the
Activity but not the process, the Application is the correct scope.

The engine is main-thread-only (ExoPlayer requires single-threaded access
from its creating thread).

`PlaybackActivityState` summarizes three independent reasons to retain
the foreground service:

- Sounds currently playing, including playback fades.
- Pending asynchronous folder loads.
- Sounds awaiting automatic resumption after transient audio focus loss.

Manually paused sounds alone do not require a foreground service.

The engine publishes this state after complete synchronous transitions
using `withPlaybackTransition`. Nested transitions publish only when the
outermost transition completes, preventing intermediate inactive states
from prematurely terminating the service. Transitions must never span
suspension points.

The service promotes itself to the foreground before evaluating whether
it is still needed. It observes playback activity and stops itself when
no active or automatically resumable playback remains. Regular
state-driven termination uses `stopSelfResult(latestStartId)` to protect
against stopping a newer pending service start. Explicit task removal
is a deliberate exception, described below. The UI does not directly
stop the service.

## Reusable Playback Cleanup

`stopAllImmediately()` is the common cleanup operation for explicit exit,
task removal, the soundboard's Stop All action and the notification's
Stop All action.

It cancels pending folder loads, playback fades and segment monitoring,
releases all engine-owned players and audio focus, clears automatic
resumption state and resets transient playback state.

Cleanup is immediate, without fade-out, and preserves soundboard
configuration, audio references, user settings and the engine's ability
to play sounds again.

`releaseAll()` additionally cancels the engine's coroutine scope. It is
terminal cleanup and must not be used for ordinary playback shutdown
while the Application remains alive.

## Explicit Exit And Android Task Removal

Ordinary backgrounding, screen locking and Activity recreation do not
stop regular soundboard playback.

Removing the application task from Android Recents requests immediate
playback cleanup through `PlaybackService.onTaskRemoved()`.

Android may allocate an internal service start ID for task removal
without delivering it through `onStartCommand()`. This was reproduced
on the Samsung SM-T580 running Android 8.1 (API 27): the engine became
fully inactive, but `stopSelfResult(latestStartId)` returned false
because the internally assigned start ID had advanced. The foreground
service and its notification remained active.

Explicit task removal therefore performs engine cleanup, removes the
foreground notification with `stopForeground(STOP_FOREGROUND_REMOVE)`
and terminates the service with `stopSelf()`, independently of the
last delivered start ID. This exception must not be replaced with
the regular state-driven termination path.

The small residual race with a new playback request during immediate
application reopening is deliberately accepted rather than introducing
additional lifecycle coordination. Rapid reopening and playback
transitions are covered by regression test LC-25 in
[development.md](docs/development.md).

The navigation drawer provides an explicit Exit action when performance
lock mode is disabled. Exit and system Back from the soundboard share
the same confirmation logic:

- Playing, paused or pending playback requires confirmation.
- Without pending playback, exit proceeds without confirmation.
- Cancellation leaves playback unchanged.
- Confirmed exit stops playback immediately and removes the task using
  `finishAndRemoveTask()`.

Existing system Back behaviour in performance lock mode is preserved.

`MainActivity.onDestroy()` performs supplementary cleanup when
`isFinishing` is true. This is best-effort cleanup, particularly when
only manually paused sounds remain and the foreground service has
already stopped.

Android does not guarantee Activity destruction callbacks in every
task-removal scenario. No process termination or permanently running
service is introduced solely to cover that remaining edge case.

## Audio Focus Held Centrally, Not Per Player

ExoPlayer can manage audio focus itself via `setAudioAttributes(attrs, true)`.
With *N* players that would be *N* focus requests from one app, competing with
each other — the system grants focus to the latest requester, so our own players
would duck and pause one another.

Instead every player is built with `handleAudioFocus = false` and
`AudioFocusHolder` owns exactly one `AUDIOFOCUS_GAIN` request for the engine as
a whole: taken when playback starts and abandoned when no playing sounds
or sounds awaiting automatic resumption remain.

Transient loss pauses the playing set and remembers it so focus regain
can restore that set; `CAN_DUCK` scales every player by a shared duck
factor without touching the user's configured percentages.

Explicit playback cleanup clears the remembered set and resets the
duck factor, preventing subsequent focus regain from restarting sounds
that have been explicitly stopped.

## Volume Is Linear Amplitude, Relative To System Volume

A sound's percentage sets ExoPlayer's `volume` directly (`percent / 100`), which
scales the stream *before* the Android media volume is applied. The two
therefore compose exactly as the spec asks: the hardware keys move the whole mix
together, the in-app percentage moves one sound against the others, and the
relationship survives system volume changes with no work on our part.

The mapping is linear in amplitude, not perceptual — 50% is −6 dB, which sounds
louder than "half". A perceptual taper was considered and deferred: it makes the
displayed number stop meaning anything simple, and the right curve is easier to
choose once there is real listening feedback.

## DataStore Over Room

The sibling app uses Room; this one does not. The entire persisted state is one
short ordered list with no relations, no queries, and no history — the user has
a handful of sounds, not a journal. Room would add KSP, a schema directory,
migration tests, and a DAO to store what is naturally a single JSON document.

`DataStore<SoundLibrary>` with a `kotlinx.serialization` codec covers it in two
small files, and keeps all list logic in `SoundLibrary` as pure functions that
unit-test without an Android runtime. Revisit if sounds ever gain
cross-references, tags, or a play history.

A malformed file deserializes to an empty board rather than throwing. The board
is rebuildable in seconds, so refusing to launch would be the worse failure.

## Reference Picked Files By URI, Copy Audio Only During Explicit Backup And Restore

The spec asks for this explicitly, and it is also the right default: audio files
are large, users already have them organised, and silently duplicating them into
app storage doubles disk use and creates a second copy that drifts.

The picker uses `ACTION_OPEN_DOCUMENT` (via `OpenMultipleDocuments`), **not**
`ACTION_GET_CONTENT` — only the former returns URIs whose read permission can
be persisted with `takePersistableUriPermission` and survive a reboot. The
permission is released when the last reference to the URI is removed across
all soundboards, so multiple sound tiles can safely reference the same file
or folder without invalidating each other's access.

Explicit ZIP backup and restore is an exception to the no-copy default.
ZIP backups include associated audio data, and restoration can extract audio
into internal app storage or a user-selected local storage folder.
JSON configuration import and export retain audio references without copying
audio files.

The cost is that the app cannot guarantee a sound still plays: the file may be
moved, renamed, deleted, or its grant revoked. That is surfaced honestly as a
`PlaybackStatus.UNAVAILABLE` row the user can see and delete, rather than hidden
behind a silent failure.

## Disable Android System Backup

Soundboard NG deliberately disables automatic Android system backup and
uses explicit, user-controlled offline export and import instead.

The original implementation excluded only the DataStore directory from
Android backup because restored audio URI references might no longer
have valid persisted access grants on the destination installation.

As the application evolved, this partial exclusion became insufficient.
SharedPreferences, internally imported audio files and the local
configuration recovery file remained eligible for system backup.
Restoring such a subset could produce inconsistent application state:

- A restored editing lock without the corresponding soundboards.
- A restored notification permission explanation flag without the
  corresponding runtime permission.
- Internally imported audio files without their board configuration.
- A recovery file containing inaccessible audio references.

Automatic backup of audio files also introduces unnecessary storage
and privacy concerns and may exceed Android cloud backup quotas.

The application therefore uses defense in depth:

- `AndroidManifest.xml` sets `android:allowBackup="false"`.
- `res/xml/backup_rules.xml` excludes all nine supported storage
  domains for Android 11 and lower.
- `res/xml/data_extraction_rules.xml` excludes all nine supported
  storage domains for both cloud backup and device-to-device transfer
  on Android 12 and higher.

The explicit exclusions supplement the manifest setting because
`allowBackup=false` alone may not disable device-to-device transfer
on every Android implementation.

This policy applies to all application data, including future
settings and installation-specific state. Normal application updates
continue to preserve existing local data. No storage migration or
automatic deletion of existing application data is introduced.

Explicit ZIP and JSON export and import, persisted SAF access and
local configuration recovery remain unchanged. ZIP export is the
intended mechanism for portable soundboard backups including audio.

A fresh installation should start with the application's default
configuration rather than automatically restored application data.

The scope is limited to the documented Android backup and transfer
mechanisms. Proprietary manufacturer transfer tools are not supported
or specifically accommodated. Previously created system backups are
not guaranteed to be deleted by this policy change.

Reference:
https://developer.android.com/identity/data/autobackup

## Version-Specific What's New Information (UF-08)

Users should be informed about relevant application changes without having
to consult a store listing or an external changelog. This is particularly
important for installations distributed outside Google Play and for users
operating the application entirely offline.

The What's New dialog is an installation-local, version-specific
notification, not a release history or a mandatory onboarding workflow.

### Display and acknowledgement

- **D1:** Display the dialog independently of the editing lock. Reading
  release information does not require editing permissions.
- **D2:** Display the dialog on both fresh installations and updates when
  the current version has assigned content. Distinguishing installation
  from update through package timestamps is unnecessary and could suppress
  useful information.
- **D3:** Compare `BuildConfig.VERSION_CODE` with the highest acknowledged
  version code. Display `BuildConfig.VERSION_NAME` in the dialog.
  Downgrades must not reset or reduce the acknowledgement.
- **D4:** Store the acknowledgement in a separate SharedPreferences file,
  `update_settings`, using the integer key
  `last_acknowledged_version_code`. A missing value is represented by 0.
  Persist acknowledgements synchronously using `commit()` and update the
  application-local cached value only after successful persistence.
  This state is not included in portable backups. Android system backup
  remains disabled.
- **D5:** Display only information assigned to the current version.
  Do not accumulate messages from skipped releases or provide a permanent
  What's New menu entry. Long-term feature documentation belongs in the
  planned external user manual.
- **D6:** Maintain concise, user-oriented English and German content.
  Describe relevant improvements rather than reproducing technical
  commit messages or generated changelogs.
- **D7:** Automatically acknowledge a newer version without assigned
  content. Previously acknowledged versions and downgrades require no
  action. If automatic persistence fails, continue application startup
  and retry on the next Activity creation.

### Content and release management

- **D8:** Store localized content in native Android string resources.
  `WhatsNewContent` explicitly maps exact version codes to message
  resource IDs. Never fall back to content from a previous release.
  An empty mapping is valid.
- **D9:** Content selection and localization are manual editorial release
  preparation tasks. Assign content to the actual version code after
  Release Please has synchronized the release metadata and before the
  final release PR checks and approval. A release may deliberately have
  no assigned content.

Do not introduce a separate current-version constant or change the
existing version synchronization mechanism. What's New content is
independent of generated changelogs and Fastlane release notes.

The first actual release containing UF-08 must validate the editorial
integration with the existing Release Please workflow. Feature acceptance
uses temporary test content instead of prematurely assigning a future
release version.

### UI and startup coordination

- **D10:** Use a native Material 3 `AlertDialog` with a localized title,
  version information, scrollable content and one OK button. Support
  landscape orientation and increased system font sizes.
- **D11:** Only explicit confirmation with successful persistence closes
  the dialog. Disable dismissal through Back or outside taps. Leaving
  the application without confirmation must not acknowledge the version.
  On persistence failure, keep the dialog open, display a localized
  error and allow another confirmation attempt.
- **D12:** Give What's New priority over the existing notification
  permission explanation. Compose the notification permission workflow
  only after What's New processing has completed. Keep `AppScaffold`
  composed independently of the startup dialogs. A generic dialog
  management framework is unnecessary.
- **D13:** Do not change playback state, audio focus, engine or service
  lifetime as part of displaying or acknowledging release information.

### Implementation and verification

The implementation separates responsibilities:

- `WhatsNewAction` and `determineWhatsNewAction()`: pure version and content decision logic.
- `WhatsNewContent`: exact version-to-resource mapping.
- `UpdateSettings`: installation-local acknowledgement persistence.
- `SoundboardApp`: application-scoped settings instance.
- `WhatsNewDialog`: presentation without direct persistence access.
- `MainActivity`: startup dialog coordination.

No additional dependencies, navigation destinations or dependency
injection infrastructure are required.

**D14:** Cover the pure decision logic and exact content mapping with JVM
unit tests. Verify platform persistence, dialog behaviour, localization,
startup ordering, lock mode, playback regression and backup independence
on physical Android 8.1 and current Android devices.

Temporary test content and mappings must not remain in the feature
commit. Instrumented tests are not introduced as part of UF-08.
Actual storage write failures are not covered by the JVM tests.

See `docs/testing/uf-08-acceptance.md` for the acceptance procedure,
results and test limitations, and `docs/deployment.md` for the editorial
release preparation workflow.

## Notification: Summary Plus "Stop All"

Android's standard notification layout shows at most three actions, and this app
can have any number of sounds playing. Per-sound controls would need a custom
`RemoteViews` layout that degrades past three or four rows.

The notification reports a count ("3 sounds playing") when sounds are
playing, or a status message while folder audio is loading or playback
is temporarily paused awaiting audio focus regain.

It provides a single "Stop all" action, and tapping the notification
opens the app where per-sound control already lives.

Stop All performs immediate playback cleanup rather than pausing sounds.
It also cancels pending loads and automatic resumption. The foreground
notification is removed when the service terminates.

Playback continues if the user denies `POST_NOTIFICATIONS`; the
notification and its Stop All action are unavailable in the notification
drawer.

## One-Shot And Simultaneous Playback Defaults

The original Soundboard was designed primarily as a soundscape mixer, with
continuous looping as its default behaviour.

Soundboard NG also targets theatre, live performances and individual audio
cues. Feedback from closed testing showed that automatic looping and simultaneous
playback were confusing for new users.

New installations therefore default to one-shot playback and disabled
simultaneous playback. Both behaviours remain configurable, and existing
persisted settings and sound configurations are preserved.

Segment previews respect the simultaneous playback setting. Opening or editing
the segment dialog does not interrupt playback. Starting a preview stops
currently playing sounds only when simultaneous playback is disabled.

Unlike regular soundboard playback, segment previews are editor-local.
They stop when the editor's lifecycle reaches `ON_STOP` and do not resume
automatically when the user returns. The preview player is released when
the dialog is disposed.

Explicit segmented controls distinguish one-shot from looping playback and
make the available tap behaviours directly visible.

## Whole Row Toggles Playback

The spec puts a play/pause button on the right of each card. That button is
there, but the whole card is also clickable and does the same thing: it is a far
easier target on a phone, and it makes the card's ripple mean something. The
volume percentage and long-press gesture keep their own handling, so the row tap
is unambiguous.

## Navigation Drawer For Application Destinations

A `ModalNavigationDrawer` behind a hamburger provides access to board
selection, board management, settings, backup and restore, About, and Licenses.

The drawer includes an explicit back arrow to return to the soundboard
without requiring the Android system back gesture or button.

Classic `navigation-compose` rather than local state, matching the sibling app.
It costs one dependency, and buys correct system-back behaviour and
`saveState`/`restoreState` on the board's scroll position for free; hand-rolled
screen switching gets both of those wrong by default.

Unlike the sibling, the top bar is **not** hoisted into `AppScaffold`. The board
needs a FAB and a "stop all" action that the other screens have no use for,
and hoisting would mean threading `SoundboardViewModel` up past screens that
don't want it. Each screen renders its own `DrawerScaffold` instead, which is
the shared top bar plus a hamburger, with slots for whatever chrome that screen
adds.

## The Licence List Is Hand-Maintained

`ui/about/LicensesScreen.kt` holds a literal `DEPENDENCIES` list. The obvious
alternative — Google's OSS-licences Gradle plugin — generates the list
automatically but is part of Play Services, which is not free software and would
undermine the F-Droid goal outright.

So the list is written by hand and grouped by project rather than by Maven
coordinate, since listing every `androidx.*` artifact separately is noise when
they share a licence. **It must be updated whenever
`gradle/libs.versions.toml` changes.** A stale list here is a compliance
problem, not a cosmetic one.

## Multi-Select When Adding Sounds

The picker uses `OpenMultipleDocuments` rather than `OpenDocument`. Adding
ambience happens in batches — a folder of field recordings, not one file — and
the single-select flow meant re-opening the picker once per file.

The batch is added in a single DataStore write, with display names resolved
before the transaction opens so one slow content provider can't hold it. A file
whose permission can't be persisted is skipped rather than failing the batch:
losing one file out of thirty shouldn't lose the other twenty-nine.

Note Android caps how many persisted URI grants an app may hold (512 on current
versions, 128 historically). Well beyond a plausible board, but it is the reason
grants are released on delete rather than left to accumulate.

## The Volume Percentage Is A Button, Not A Label

First pass rendered the percentage as a bare `TextButton`, and it read as a
status readout — nothing said "tap me". It is now a filled pill with a speaker
icon, in the same colour as the play button beside it, so the two read as one
cluster of controls sitting on the card. The icon switches to a muted speaker at
0% so a silenced sound is obvious without reading the number.

## No Dependency Injection Framework

Matching the sibling app. Two objects (`SoundRepository`, `SoundboardEngine`)
are constructed in `SoundboardApp` and reached through a `CreationExtras`
helper. Hilt would be more machinery than the graph justifies. Don't add one
without discussing it.

## GPL-3, Targeting F-Droid

Matching the sibling app. Every shipped dependency must itself be free software,
because F-Droid builds from source and requires the whole app transitively to
qualify. In practice: AndroidX and Kotlin-stdlib-class libraries only — no Google
Play Services, no Firebase, no closed-source SDKs. `androidx.media3` is
Apache-2.0 and qualifies. Compose's dynamic color API is a pure AndroidX API
despite the "Material You" branding, and is fine.

## SDK Levels: minSdk 26, targetSdk 36, compileSdk 37

Matching the sibling app. minSdk 26 (Android 8.0) gives notification channels
and `AudioFocusRequest` natively, so there are no compat branches in the audio or
notification code. targetSdk stays one below compileSdk until API 37's behaviour
changes are reviewed.

## Reordering Is A Separate Mode, Not A Long-Press Overload

The board already used long-press on a row to open the delete sheet. Adding
drag-to-reorder on the same row means either teaching long-press to mean two
different things (menu vs. drag start), or moving delete somewhere else so
long-press is unambiguous. Both are workable; the app instead adds an explicit
"rearrange" toggle in the top bar that swaps the whole list for
`ReorderableSoundList` — a different row entirely, with a dedicated drag handle
and a trailing delete icon, tap-to-play disabled. Normal mode is completely
unchanged.

The toggle also gives rearrange mode a natural home for the one-shot sort
shortcuts (name, volume, currently-playing) — thinking of the toggled state as
"the board as a table" rather than "drag mode" is what made this the right
split, not just a gesture-conflict workaround.

Sort shortcuts and a completed drag both go through
`SoundLibrary.reordered(order)` — a single "apply this id order" primitive — so
a sort is a one-time write, not a continuously maintained mode; the user can
drag again immediately after tapping a sort chip. "Currently playing" is the
one sort that can't be a pure `SoundLibrary` function, since playback status is
live engine state the library doesn't have — so all three sorts are computed in
`ReorderableSoundList` from `SoundRowState`, which already carries it. (They
started out in `SoundboardViewModel`, but that routes the order change through
a DataStore round-trip, which breaks the same-frame requirement below.)

Two scroll behaviours of `LazyColumn` shape the implementation. Foundation pins
scroll position to the first visible item's *key* when the item list changes
(`LazyListScrollPosition.updateScrollPositionIfTheFirstItemWasMoved`) — usually
what you want, but here it means (1) a drag swap involving the topmost visible
row scrolls the whole viewport along with it, and (2) a re-sorted board "jumps
to a random place" as the anchor follows whatever row happened to be on top.
An explicit `scrollToItem` clears the stored anchor key
(`requestPositionAndForgetLastKnownKey`), so both fixes request the desired
position in the same frame as the order change: re-pin the current position on
every swap (position-wise a no-op; it only disarms the anchor), and request the
top on a sort. Sorts are applied to the list's working order synchronously and
only then persisted via `commitOrder`, because the scroll request has to land
in the same frame as the order change to beat the anchor restore — any
round-trip in between lets a measure re-populate the anchor key first.

Drag mechanics are hand-rolled (`detectDragGestures` + `LazyListState.layoutInfo`
to find item bounds and swap), matching how `VolumeDial` already does custom
gesture handling in this codebase, rather than adding a third-party
reorderable-list dependency — Compose Foundation 1.12 (the version this app is
on) has no built-in list-reorder API. Revisit if a future Foundation release
ships one; hand-rolled swap-threshold math is the kind of code that's fine to
delete in favor of a first-party API.

## Releases Are Gated By A Release PR, Not By Merging To Main

Merging to `main` grooms a standing release PR; merging *that* PR is what tags a
version and publishes. The alternative — release on every merge to `main` — was
rejected for two reasons. It makes every merge a public release, with no way to
batch three commits into one version. And it needs CI to push a version-bump
commit directly to `main`, which means either leaving `main` unprotected or
granting a bot a branch-protection bypass. The release-PR model needs neither:
the bot only ever opens a PR, and a human merge is the deliberate act.

Release Please manages the release PR, tags and GitHub releases.
A reusable synchronization workflow validates the release PR and
synchronizes derived version files before maintainer approval.

Both workflows use a repository-scoped fine-grained PAT provided through
`RELEASE_PLEASE_TOKEN` for authenticated write operations. This allows
release PR creation and synchronization pushes to trigger normal CI
events without the restrictions associated with `GITHUB_TOKEN`.

The regular `GITHUB_TOKEN` remains read-only. There is no fallback to
it for release write operations, no branch-protection bypass and no
automatic release PR approval or merge.

Android binary signing, physical-device acceptance and publication
remain separate, controlled maintainer operations.

See `docs/github-workflows.md`, `docs/deployment.md` and `docs/secrets.md`
for workflow details, operational procedures and credential management.

## `versionCode` Is Derived From `version.txt`, And Stays A Literal

`version.txt` is the source of truth; `versionCode` is computed from it as
`major * 1000000 + minor * 1000 + patch` by `scripts/sync-version.sh`. Deriving
it means it cannot drift from the version name, and it rises with any semver
bump — which matters because Play permanently rejects a `versionCode` it has
already seen for an app, including from a deleted release.

The obvious tidier implementation is to compute it inside `app/build.gradle.kts`
from `versionName`. That was rejected: F-Droid's update bot regex-parses
`versionCode` and `versionName` textually out of the Gradle file to notice a new
version, so an expression there ends automatic f-droid.org releases with no
error anywhere. Generating literals into the file keeps both properties. CI runs
`scripts/sync-version.sh --check` so the generated values cannot go stale.

## F-Droid Distribution: Public Repository And Optional Self-Hosting

Soundboard NG targets distribution through f-droid.org in addition to
Google Play and signed APKs published through GitHub Releases.
The f-droid.org submission is pending.

f-droid.org provides discovery through the existing F-Droid client.
It builds and signs applications on its own infrastructure and follows
its own review and release schedule.

A self-hosted F-Droid repository is an optional additional distribution
channel. It would allow maintainer-controlled publication timing, but
users would need to add the repository URL manually.

The repository retains configuration, metadata and publication tooling
for this option. Self-hosted publication is not currently active.
Historical upstream configuration, package IDs, URLs and signing
requirements must be validated before activation.

Distribution channels using different signing keys cannot provide
in-place updates to each other's installations. Reproducible builds
may offer a future solution for compatible signing across channels.

If self-hosting is activated, publication must preserve the intended
repository history and index rather than accidentally replacing
previously published releases.

See `docs/deployment.md` for distribution procedures and
`docs/secrets.md` for credential requirements.

## The f-droid.org Submission File Carries No Comments

`fdroid/fdroiddata/dev.co508.soundboard.yml` has no header explaining itself,
unlike every other metadata file in this repo. That's deliberate, discovered
the hard way: fdroiddata's CI runs `fdroid rewritemeta` on any changed metadata
file and fails the job on any diff it produces, and `rewritemeta`
unconditionally strips every leading comment. A header there survives exactly
one lint pass before their own tooling deletes it and breaks CI on the next
unrelated change. The explanation lives in `fdroid/fdroiddata/README.md`
instead, a file `rewritemeta` never touches, along with the commands to verify
a change is already in canonical form before opening the MR.

The same file also carries `AutoName: 508.dev Soundboard`, matching the
`app_name` string resource exactly, for the same reason: any app with
`RepoType` set and `UpdateCheckMode` other than `None`/`Static` gets its
display name auto-derived from the built manifest by fdroiddata's
`checkupdates` job on every CI run, which fails on any diff that produces.
Leaving the field out doesn't skip the check — it guarantees the first run
adds it and fails.

## Store Metadata Lives In `fastlane/`, Not In Each Store's Own Format

Google Play, the optional self-hosted F-Droid repository and f-droid.org
require overlapping store listing metadata and release notes. The
`fastlane/metadata/android/<locale>/` convention is the canonical source
for this content. Maintaining separate store-specific copies would create
unnecessary duplication and increase the risk of inconsistent listings.

The repository maintains English (`en-US`) and German (`de-DE`) store
listings, including titles, short and full descriptions, app icons,
feature graphics and device-specific screenshots. Text files use UTF-8
without BOM and LF line endings.

Store screenshots are also referenced directly from the README. Additional
documentation images live under `docs/screenshots/`. This avoids duplicate
image files while allowing documentation-specific illustrations.

Release automation generates English release notes under
`en-US/changelogs/`. German release notes are not generated automatically.

Google Play listing updates and binary publication remain controlled manual
operations. Final approved store metadata is synchronized back into the
repository if changes were required during review. Store listing updates
do not require a new binary release.

F-Droid distribution uses the same canonical metadata where supported.
Store-specific requirements and optional self-hosted publication tooling
must be validated before use.

This approach keeps release automation independent of store-specific
credentials and publication mechanisms while maintaining consistent,
version-controlled listing metadata.

See `docs/deployment.md` for the directory structure, maintenance rules
and publication procedures.

## Deferred: Instrumented (`androidTest`) Coverage

JVM unit tests cover pure logic, including library mutations, persistence
round-trips, corruption handling, volume mapping and the derived
foreground-service requirements represented by `PlaybackActivityState`.

The playback lifecycle changes for UF-06 and UF-07 extend unit test
coverage of the service lifetime decision logic. These tests do not
exercise actual ExoPlayer behaviour, asynchronous engine transitions
or the Android foreground service lifecycle.

Introducing instrumented test infrastructure as part of these changes
was deliberately deferred to keep the implementation and review scope
focused.

Instrumented coverage of the playback engine and foreground service
lifecycle is tracked as a separate backlog item. It should include
reproducible audio test fixtures, reusable playback cleanup, pending
folder loads, service lifecycle transitions and audio focus handling.

The UF-06 and UF-07 device acceptance demonstrated that a pending
asynchronous folder load cannot reliably be reproduced through
manual interaction, even with approximately 1,000 audio files on
the Android 8.1 test tablet.

Future instrumented tests must provide a deterministic way to
hold an asynchronous folder load in progress and verify cancellation
through all four playback cleanup paths:

- Android task removal (LC-04).
- Explicit exit (LC-12b).
- Stop All from the application UI (LC-14b).
- Stop All from the playback notification (LC-15b).

For each cleanup path, verify that:

- The pending folder load is cancelled.
- No delayed player creation or playback occurs after cancellation.
- The derived `PlaybackActivityState` returns to its inactive state.
- The foreground service and its notification terminate.
- Subsequent playback remains functional.

Use controlled test fixtures or suitable test seams rather than
artificial loading delays in production code.

Successful rapid folder playback start and stop tests do not replace
deterministic verification of cancellation during a pending load.

Until that coverage is available, lifecycle changes require explicit
manual regression testing on physical devices, including the supported
Android 8.1 test tablet and a current Android device.

Instrumented tests complement rather than replace physical-device
acceptance testing. SAF permission persistence and other platform
integration behaviour also remain candidates for future instrumented
coverage.

See `docs/development.md` for the manual regression test procedure
and `docs/testing/uf-06-07-acceptance.md` for the recorded device
acceptance results and accepted test limitations.

## Restore-Local SAF Directory Index

External ZIP restore previously listed the target directory and queried
individual document display names for every audio file. AndroidX
DocumentFile 1.1.0 does not cache these names, resulting in quadratic
provider-query growth for large folders. A restore of 1,058 audio files
(including one folder with 1,001 files) took approximately 70-72 minutes
on the Android 8.1 reference tablet.

The alternatives considered were caching DocumentFile metadata, issuing
one batched query per file, and using a restore-local index populated
by a batched DocumentsContract query. We chose the latter: it eliminates
repeated directory scans and individual name queries and, importantly,
does not silently treat detectable query failures as empty directories.

The index includes all direct children, uses case-insensitive name
matching with first-match semantics and tracks opaque document IDs
case-sensitively. It is updated after successful creation and discarded
at the end of the restore. No persistent cache, new dependency or
backup-format change is needed.

An index is a snapshot, not exclusive ownership of external storage.
Before writing or registering a newly created document for rollback,
validate its returned URI, ID and metadata, including the requested
name, document type and known empty size for files. An unexpected
provider result must not be written to or automatically deleted merely
because its ID was absent from the index. Leaving an unverified empty
document is preferable to potentially deleting existing user data.
Rollback retains the existing conservative policy and skips directory
deletion when an empty directory cannot be verified.

Concurrent modifications by external applications are not fully
synchronized; the implementation relies on the local Android storage
provider's create-document contract. A fresh metadata check cannot
eliminate all races or prove the correctness of a faulty provider.

The existing SHA-256 deduplication, numbered filenames, ADD/REPLACE
semantics, persisted SAF permissions and app-internal restore remain
in place. On the reference tablet, the original 1,058-file restore
completed in 61 seconds after the fix.

See [SAF restore performance acceptance](docs/testing/saf-restore-performance-acceptance.md)
for measurements, device results and test limitations.
