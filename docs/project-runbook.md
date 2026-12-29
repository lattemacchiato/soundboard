# Soundboard NG – Projektdokumentation und Runbook

**Repository:** https://github.com/lattemacchiato/soundboard
**Basis:** Fork von `508-dev/soundboard` (GPL-3.0)

Dieses Runbook beschreibt die dauerhaften Arbeitsabläufe. Aktueller Quellcode, Git-Stand und tatsächliche CI-Ergebnisse sind maßgeblich. Technische Details stehen in den verlinkten Dokumenten.

## 1. Projekt und Entwicklungsumgebung

| Eigenschaft            | Wert                                               |
|------------------------|----------------------------------------------------|
| Windows                | Windows 11, `C:\dev\soundboard`                    |
| Ubuntu                 | Ubuntu 24.04, `~/AndroidStudioProjects/soundboard` |
| Technologie            | Kotlin, Jetpack Compose, Gradle, Media3, DataStore |
| Referenzgerät          | Samsung Galaxy Tab A (2016), Android 8.1 / API 27  |
| Weiteres Testgerät     | Samsung Galaxy S24                                 |
| Release Application ID | `de.lattemacchiato.soundboardng`                   |
| Debug Application ID   | `de.lattemacchiato.soundboardng.debug`             |

Die App ist kostenlos, werbefrei, trackingfrei, Open Source und vollständig offline nutzbar. Release und Debug sind getrennte Installationen mit separaten Daten. Soundboard NG ist nicht Modern QuickDial; keine projektspezifischen Konfigurationen des anderen Projekts übernehmen.

## 2. Arbeitsweise und Git-Strategie

Zu Beginn jeder Entwicklungssitzung Betriebssystem abfragen, aktuellen Branch und Arbeitsbaum prüfen und mit dem Remote synchronisieren. In kleinen Schritten arbeiten: einen konkreten Schritt ausführen, Ausgabe prüfen, erst dann fortfahren. Vor Umbauten Implementierung und Abhängigkeiten prüfen und die Lösung abstimmen. Befehle an PowerShell oder Bash anpassen; siehe [development-workstations.md](development-workstations.md).

```bash
git branch --show-current
git status -sb
git fetch origin
git log -5 --oneline
```

Nur bei sauberem Arbeitsbaum und passendem Tracking-Branch `git pull --ff-only` ausführen. Lokale Änderungen und nicht zugehörige untracked Dateien erhalten; keine destruktiven Resets oder pauschalen Staging-Befehle.

- `main`: stabiler Release-Zweig; Änderungen ausschließlich über PRs.
- `develop`: Integration; neue Features und Fixes auf separaten Branches vom aktuellen `develop` entwickeln.
- Feature-/Fix-PRs nach `develop` per Squash-Merge; PR-Titel als Conventional Commit.
- Promotion `develop` → `main` und Release-Please-PRs per normalem Merge-Commit, nicht Squash oder Rebase.
- Release-Please-Branches nicht für Feature-Entwicklung verwenden.

### Qualitätsprüfung

Vor Commit, Merge und Release vollständige Qualitätsprüfung durchführen. Formatierung bei Bedarf korrigieren und Diff prüfen.

```bash
./gradlew ktlintFormat
git diff --check
bash scripts/check-all.sh
git status -sb
```

`check-all.sh` umfasst die Release-Skripttests, Versionskonsistenz, `./gradlew check` und Debug-Build. Unter Windows Bash-Skripte mit Git Bash ausführen. Geänderte Workflows zusätzlich mit `actionlint` prüfen. Physische Gerätetests entsprechend dem Änderungsumfang durchführen.

Nur beabsichtigte Dateien explizit stagen, Commit prüfen und Branch pushen. Am Sitzungsende Remote-Synchronisierung und Arbeitsbaum erneut prüfen. Keine unvollständigen Änderungen auf gemeinsame Branches übertragen.

## 3. Produktentscheidungen

- Mehrere Boards mit unabhängigen IDs; letztes Board nicht löschbar, Löschen mit Bestätigung.
- Einzeldateien und Ordner als unabhängige Kacheln; Mehrfachreferenzen derselben Datei oder desselben Ordners erlaubt.
- Loop oder One-Shot, Tap-Verhalten, Lautstärke und Fades; Segmente nur für Einzeldateien.
- Ordner alphabetisch oder Shuffle ohne Wiederholung innerhalb eines Durchlaufs; bei Loop + Shuffle neue Mischung je Durchlauf.
- Boardwechsel stoppt alle laufenden Sounds; persistenter Lock-Modus schützt die Bedienung.
- Offline-Importe, persistente SAF-Zugriffe, interne oder lokale externe Audioablage; keine Cloud-Abhängigkeit.
- Vollständige und selektive ZIP-Backups; bestehende Backup-Formate berücksichtigen.
- Android-Systembackup und regulärer Android-Gerätetransfer für App-Daten deaktiviert; ausschließlich explizite Offline-Exporte und -Importe als vorgesehener Sicherungsweg. Reguläre App-Updates erhalten lokale Daten.
- Deutsch und Englisch; bei Änderungen aktuelle Implementierung und Ressourcen prüfen.
- Neue Installationen: Loop und gleichzeitige Wiedergabe standardmäßig aus; bestehende Einstellungen erhalten.

Konkrete Klassen und Implementierungsdetails vor Änderungen im Repository prüfen. Funktionsumfang im README aktuell halten. Store-Screenshots zentral unter `fastlane/metadata/android/` in den Sprachverzeichnissen `en-US` und `de-DE` pflegen und im README direkt referenzieren. Ergänzende Dokumentationsbilder unter `docs/screenshots/` ablegen.

## 4. Versionierung und CI

`version.txt` ist die maßgebliche Versionsquelle. Release Please aktualisiert sie zusammen mit `.release-please-manifest.json` und `CHANGELOG.md`. `scripts/sync-version.sh` erzeugt die abgeleiteten Gradle-Versionen und den englischen Fastlane-Changelog.

```text
versionCode = MAJOR * 1000000 + MINOR * 1000 + PATCH
```

```bash
bash scripts/sync-version.sh --print
bash scripts/sync-version.sh --check
bash scripts/sync-version.sh --check --expect-version X.Y.Z
```

`X.Y.Z` durch die tatsächliche Version ersetzen. Ohne Modusargument schreibt das Skript die abgeleiteten Dateien; `--print` ist keine vollständige Konsistenzprüfung. Versionsangaben in Gradle bleiben einfache Literale für F-Droid. Keine manuellen Versionssprünge bei Feature-Entwicklung.

CI prüft Skriptregressionen, Versionskonsistenz, ktlint, Unit-Tests, Android Lint und Debug-Build. Pflichtchecks für `main`: `build` und `conventional-commit`; Strict Checks aktiviert, PR erforderlich, derzeit keine verpflichtenden Reviews. Maßgeblich sind die tatsächlichen Repository-Einstellungen.

Details: [github-workflows.md](github-workflows.md), [deployment.md](deployment.md), [secrets.md](secrets.md).

## 5. Release-Ablauf

### Rollout-Hinweis

Die neue Release-Automatisierung ist implementiert, aber noch nicht produktiv validiert. Vor Integration in `main` lokale und GitHub-CI-Prüfungen abschließen und `RELEASE_PLEASE_TOKEN` bereitstellen. Repository-weite Actions-Sicherheitseinstellungen erst nach Integration der angepassten Workflows aktivieren. Bis dahin gilt das bisherige manuelle Verfahren. Die vollständige Automatisierung beim nächsten regulären Release prüfen; keine künstlichen Releases erzeugen.

### A – Integration und Promotion

1. Features getestet und per Squash-PR in `develop` integrieren.
2. `develop` synchronisieren, Quality Gate ausführen, Release-Umfang prüfen.
   Benutzerrelevante Änderungen für What's New bewerten und gegebenenfalls
   redaktionelle Texte auf Deutsch und Englisch vorbereiten.
3. PR `develop` → `main` mit Conventional-Commit-Titel erstellen; Pflichtchecks abwarten.
4. Normalen Merge-Commit verwenden. Kein direkter Push nach `main`.

### B – Release Please

1. Release-Please-Lauf und erzeugten bzw. aktualisierten Release-PR prüfen.
2. Automatische Synchronisierung der Gradle-Version und des Fastlane-Changelogs abwarten.
3. What's-New-Inhalte dem tatsächlich synchronisierten VersionCode zuordnen
   oder bewusst auf Inhalte für dieses Release verzichten. Redaktionelle
   Änderungen vor der abschließenden PR-Prüfung committen.
   Vorgehen siehe [deployment.md](deployment.md).
4. PR-Diff einschließlich Release-Notes und What's-New-Zuordnung prüfen;
   keine unerwarteten Dateien akzeptieren.
5. `build` und `conventional-commit` für den aktuellen Head-Commit abwarten. Ein initialer CI-Fehler vor dem Sync-Commit ist möglich; ältere Checks ersetzen keine aktuellen Checks.
6. Release-PR per normalem Merge-Commit mergen; erfolgreichen Release-Please-Lauf, Tag und GitHub-Release kontrollieren.

```bash
gh run list --workflow release-please.yml --limit 5
gh pr list --base main --state open
gh pr view 42 --json number,title,headRefOid,statusCheckRollup
gh pr checks 42 --watch
```

`42` durch die tatsächliche PR-Nummer ersetzen. Bei Sync-Fehler Ursache beheben und gegebenenfalls Recovery starten:

```bash
gh workflow run sync-release-version.yml --ref main -f pr_number=42
```

Keine Force-Pushes, keine Umgehung der Pflichtchecks und kein manueller CI-Dispatch als Ersatz. PAT-Fehler nach [secrets.md](secrets.md) behandeln.

### C – Release-Stand lokal synchronisieren

```bash
git switch main
git pull --ff-only origin main
git fetch origin --tags
git status -sb
git rev-parse HEAD
git rev-parse 'vX.Y.Z^{commit}'
bash scripts/sync-version.sh --check --expect-version X.Y.Z
bash scripts/check-all.sh
```

Version ersetzen. HEAD muss dem Release-Tag entsprechen; bei inzwischen weiterentwickeltem `main` einen sauberen Checkout des Tags verwenden. Erst danach Produktionsartefakte bauen.

## 6. Lokale Release-Abnahme und Veröffentlichung

### Signierung und Build

Bestehenden Produktionskeystore verwenden; lokale Konfiguration über `keystore.properties` oder unterstützte Umgebungsvariablen. Keine Signierdaten in GitHub Actions übertragen. Siehe [secrets.md](secrets.md).

```bash
./gradlew clean assembleRelease bundleRelease
APK=app/build/outputs/apk/release/app-release.apk
AAB=app/build/outputs/bundle/release/app-release.aab
cat app/build/outputs/apk/release/output-metadata.json
APKSIGNER="$(find "$HOME/Android/Sdk/build-tools" -name apksigner -type f | sort -V | tail -n 1)"
"$APKSIGNER" verify --verbose --print-certs "$APK"
jarsigner -verify -verbose -certs "$AAB"
keytool -printcert -jarfile "$AAB"
```

Bash-Beispiel für Ubuntu; unter Windows SDK-Pfad und Befehle entsprechend anpassen. APK und AAB auf erwartete Version, Package-ID und Signieridentität prüfen. APK-Signaturschema v2 genügt für Android 8.1. Warnungen des Signaturwerkzeugs von tatsächlichen Prüffehlern unterscheiden.

Historisch bestätigter Release-Zertifikatsfingerabdruck (SHA-256): `9d9c85cd80039d1528a5cfeb4824bc9bc52cd0c0d93a57ad4f07ad371479a5b0`. Mit dem tatsächlich verwendeten Produktionszertifikat abgleichen; Play App Signing kann eine andere Signieridentität verwenden.

### Physische Gerätetests

```bash
adb devices
adb shell dumpsys package de.lattemacchiato.soundboardng | grep -E 'versionCode=|versionName='
adb install -r "$APK"
adb shell dumpsys package de.lattemacchiato.soundboardng | grep -E 'versionCode=|versionName='
```

Bei mehreren Geräten `adb -s <SERIENNUMMER>` verwenden. Bei `INSTALL_FAILED_UPDATE_INCOMPATIBLE` nicht deinstallieren, sondern Signatur und Datensicherung prüfen.

Verbindliche Regressionstests auf dem Galaxy Tab A:

1. Update erfolgreich, erwartete Version, vorhandene Boards, Sounds und Einstellungen erhalten.
2. Einzelne Sounds abspielen und stoppen.
3. Ordnerwiedergabe einschließlich Shuffle ohne Wiederholung.
4. Boardwechsel und Stop-All.
5. Lock-Modus und Schutz gegen unbeabsichtigte Mehrfachauslösung.
6. Backup-/Restore-Bildschirm und Einstellungen prüfen.
7. Vollständiges ZIP-Backup mit Ordnersounds erstellen und außerhalb der App sichern; Restore kontrolliert durchführen und Wiedergabe prüfen. Vor einem Restore produktive Daten sichern.
8. Release-spezifische Regressionstests durchführen und dokumentieren.
9. What's New am tatsächlichen Release-Artefakt prüfen: korrekte Version,
   vorgesehene lokalisierte Inhalte, Anzeige bis zur Bestätigung
   und erneuter App-Start ohne Dialog. Bei Releases ohne zugeordnete
   Inhalte darf kein What's-New-Dialog erscheinen.
   Siehe [UF-08-Abnahme](testing/uf-08-acceptance.md).

### GitHub und Google Play

Nur die tatsächlich getestete APK veröffentlichen. Beispiel in Bash:

```bash
VERSION=$(cat version.txt)
mkdir -p dist
cp "$APK" "dist/Soundboard-NG-v${VERSION}.apk"
sha256sum "$APK" "dist/Soundboard-NG-v${VERSION}.apk"
gh release upload "v$VERSION" "dist/Soundboard-NG-v${VERSION}.apk"
gh release view "v$VERSION" --json tagName,isDraft,isPrerelease,assets
```

Prüfsummen müssen übereinstimmen. Keine Binärdateien committen, kein `--clobber` ohne ausdrückliche Entscheidung. AAB manuell über Play Console in den vorgesehenen Track hochladen; Release-Notes, Rollout und Warnungen prüfen. Einreichung, Freigabe und tatsächliche Verfügbarkeit getrennt dokumentieren. F-Droid bleibt ein separater Veröffentlichungsweg.

#### Veröffentlichungsstatus

Stand 14.12.2026:

- GitHub Releases: signierte APK verfügbar.
- [Google Play](https://play.google.com/store/apps/details?id=de.lattemacchiato.soundboardng): v1.7.1 (versionCode 1007001) öffentlich verfügbar.
- Offizieller F-Droid-Katalog: Einreichung erfolgt, Review ausstehend.

#### Store-Metadaten

- Maßgebliche Quelle: `fastlane/metadata/android/` mit `en-US` und `de-DE`.
- Titel, Kurz- und Langbeschreibungen, App-Icon, Feature Graphic sowie Smartphone- und Tablet-Screenshots zentral pflegen.
- Textdateien in UTF-8 ohne BOM und mit LF speichern.
- Release Notes werden weiterhin ausschließlich für `en-US` automatisch erzeugt.
- Änderungen manuell in die Play Console übertragen und die freigegebene Darstellung prüfen. Abweichungen zwischen Repository und freigegebenen Store-Metadaten abgleichen.
- Store-Metadaten können unabhängig von einem App-Release aktualisiert werden.

Ausführliche Verzeichnisstruktur, Pflegekonventionen und Veröffentlichungsanweisungen siehe [deployment.md](deployment.md).

## 7. Release-Abschluss und Synchronisierung

`main` aktualisieren und die Release-Metadaten nach `develop` zurückführen. Zunächst prüfen:

```bash
git fetch origin
git switch develop
git pull --ff-only origin develop
git status -sb
git merge-base --is-ancestor develop origin/main
```

Bei Rückgabewert 0 ist ein Fast-Forward technisch möglich. Für die Rückführung den vereinbarten PR-Prozess `main` → `develop` mit normalem Merge verwenden, sofern eine Integration erforderlich ist; nicht squashen. Ein PR-Merge kann einen zusätzlichen Merge-Commit erzeugen, daher müssen beide Branches nicht dieselbe SHA haben. Bei Konflikten Release-Metadaten erhalten, Änderungen prüfen und Quality Gate wiederholen. Keine gemeinsamen Branches zurücksetzen oder force-pushen.

Nach Integration lokale Branches mit dem Remote synchronisieren und Versionskonsistenz prüfen. Vollständig gemergte Release-Branches identifizieren:

```bash
git fetch origin --prune
git branch -a | grep release-please
git branch -r --merged origin/main | grep release-please
```

Nur nach Prüfung nicht mehr benötigte Branches löschen. Auf dem zweiten Entwicklungsrechner vor der nächsten Sitzung ebenfalls synchronisieren.

Debug-APK neu bauen und auf dem S24 installieren, sofern Teil der Release-Abnahme:

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell dumpsys package de.lattemacchiato.soundboardng | grep -E 'versionCode=|versionName='
adb shell dumpsys package de.lattemacchiato.soundboardng.debug | grep -E 'versionCode=|versionName='
```

Build und Installation sind getrennte Schritte. Release- und Debug-Version anhand des tatsächlichen Builds prüfen.

## 8. Backlog und Projektpflege

Das Runbook ist keine historische Release-Liste. Erledigte Features anhand von `CHANGELOG.md` und aktuellem Code nachvollziehen. Offene Aufgaben und User-Feedback separat mit stabilen IDs und abgestimmter Priorität pflegen. Release-Automatisierung erst nach produktiver Validierung als vollständig abgeschlossen markieren. Lokale Signierung, Gerätetests und kontrollierte Veröffentlichung bleiben bewusst manuell.

## 9. Release-Checkliste

### Vorbereitung

- [ ] Arbeitsumgebung und Branches synchronisiert; Release-Umfang geprüft
- [ ] Feature-PRs integriert; vollständiges Quality Gate erfolgreich
- [ ] What's-New-Bedarf bewertet; gegebenenfalls DE-/EN-Texte vorbereitet
- [ ] PR `develop` → `main`, Pflichtchecks grün, normaler Merge

### Release Please

- [ ] PAT verfügbar; Release Please und automatische Synchronisierung erfolgreich
- [ ] What's-New-Inhalte dem tatsächlichen VersionCode zugeordnet oder bewusst weggelassen
- [ ] Release-PR-Diff, Fastlane-Notes und What's-New-Zuordnung geprüft
- [ ] `build` und `conventional-commit` für aktuellen Head grün
- [ ] Release-PR normal gemergt; Tag und GitHub-Release vorhanden

### Artefakte und Abnahme

- [ ] Lokaler Build-Stand entspricht Release-Tag; Quality Gate erfolgreich
- [ ] Signierte APK und für Play vorgesehenes AAB gebaut und geprüft
- [ ] Version, Package-ID und Signieridentität bestätigt
- [ ] Physisches Update und Regressionstests erfolgreich; Daten erhalten
- [ ] What's-New-Verhalten am tatsächlichen Release-Artefakt geprüft
- [ ] Getestete APK kopiert; SHA-256 identisch
- [ ] GitHub-Asset hochgeladen und kontrolliert
- [ ] Falls vorgesehen: AAB in richtigen Play-Track eingereicht; Status dokumentiert

### Abschluss

- [ ] Release-Metadaten nach `develop` integriert; Quality Gate erfolgreich
- [ ] Lokale Branches und Remote synchronisiert
- [ ] Alte Release-Branches geprüft und gegebenenfalls bereinigt
- [ ] Falls vorgesehen: Debug-APK neu gebaut, installiert und Version geprüft
- [ ] Release-Abnahme, Veröffentlichungsstatus und Backlog aktualisiert

## 10. Wichtige Dateien

| Datei                                                             | Zweck                                                |
|-------------------------------------------------------------------|------------------------------------------------------|
| `docs/deployment.md`                                              | Detaillierte Release- und Veröffentlichungsanleitung |
| `docs/github-workflows.md`                                        | CI und Release-Architektur                           |
| `docs/secrets.md`                                                 | PAT, Signierung und Recovery                         |
| `docs/supply-chain.md`                                            | Supply-Chain-Sicherheit                              |
| `docs/development-workstations.md`                                | Windows-/Ubuntu-Arbeitsumgebung                      |
| `docs/development.md`, `docs/tooling.md`                          | Entwicklung und Werkzeuge                            |
| `.github/workflows/ci.yml`                                        | CI-Qualitätsprüfung                                  |
| `.github/workflows/pr-title.yml`                                  | Conventional-Commit-PR-Titel                         |
| `.github/workflows/release-please.yml`                            | Release-Management                                   |
| `.github/workflows/sync-release-version.yml`                      | Automatischer Sync und Recovery                      |
| `release-please-config.json`, `.release-please-manifest.json`     | Release-Konfiguration und Manifest                   |
| `version.txt`, `CHANGELOG.md`                                     | Release-Version und Änderungen                       |
| `scripts/sync-version.sh`, `scripts/sync-release-pr.sh`           | Versionssync und PR-Validierung                      |
| `scripts/test-sync-version.sh`, `scripts/test-sync-release-pr.sh` | Regressionstests                                     |
| `scripts/check-all.sh`                                            | Lokales Quality Gate                                 |
| `app/build.gradle.kts`                                            | Android-Konfiguration und Signierung                 |
