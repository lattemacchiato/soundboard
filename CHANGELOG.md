# Changelog

## [1.8.0](https://github.com/lattemacchiato/soundboard/compare/v1.7.1...v1.8.0) (2026-12-29)


### Features

* add version-specific What's New dialog ([59b8ca5](https://github.com/lattemacchiato/soundboard/commit/59b8ca503e2b42497ff84e77f860d4170f261522))
* **playback:** stop playback on task removal and add explicit exit ([7349f37](https://github.com/lattemacchiato/soundboard/commit/7349f37c847d53e7698105f1d9deadfcb1f378d3))


### Bug Fixes

* **backup:** disable Android system backup for all app data ([2b1bac9](https://github.com/lattemacchiato/soundboard/commit/2b1bac9c54f8e5817cc71177978c846d8efe5fbe))
* optimize external SAF restore performance ([#49](https://github.com/lattemacchiato/soundboard/issues/49)) ([720f345](https://github.com/lattemacchiato/soundboard/commit/720f34508a85a1821a3ff83cc882215c2cb375ad))

## [1.7.1](https://github.com/lattemacchiato/soundboard/compare/v1.7.0...v1.7.1) (2026-12-06)


### Bug Fixes

* address closed testing user feedback ([34201e3](https://github.com/lattemacchiato/soundboard/commit/34201e3962c54a9ceb0a178415fd643884d218ef))
* address user feedback on playback and navigation ([e9052c6](https://github.com/lattemacchiato/soundboard/commit/e9052c6b0405965c88c7f75707b140aedc37c13a))
* address user feedback on playback and navigation ([9967757](https://github.com/lattemacchiato/soundboard/commit/9967757b24d3f1f018cdf3cbfc7a216f464fc7df))

## [1.7.0](https://github.com/lattemacchiato/soundboard/compare/v1.6.0...v1.7.0) (2026-11-23)


### Features

* link privacy policy from About screen ([a05b187](https://github.com/lattemacchiato/soundboard/commit/a05b1875ad6eb8c6fac436f409fb2bc844f547ae))

## [1.6.0](https://github.com/lattemacchiato/soundboard/compare/v1.5.0...v1.6.0) (2026-11-23)


### Features

* add bilingual privacy policy and in-app privacy notice ([#32](https://github.com/lattemacchiato/soundboard/issues/32)) ([26430b8](https://github.com/lattemacchiato/soundboard/commit/26430b8588ec321f0751b1f9b4cfa3cbff0c2765))

## [1.5.0](https://github.com/lattemacchiato/soundboard/compare/v1.4.0...v1.5.0) (2026-11-23)


### Features

* add German localization with English fallback ([#27](https://github.com/lattemacchiato/soundboard/issues/27)) ([ce75e90](https://github.com/lattemacchiato/soundboard/commit/ce75e905242aa9c333940a92d9cc9faafa9c78d5))
* improve backup restore UX and add selective JSON configuration import export ([#26](https://github.com/lattemacchiato/soundboard/issues/26)) ([a5906d3](https://github.com/lattemacchiato/soundboard/commit/a5906d3a59a842644586ba3328dec0ab51846209))
* support selective board ZIP export and import ([#25](https://github.com/lattemacchiato/soundboard/issues/25)) ([9bdb816](https://github.com/lattemacchiato/soundboard/commit/9bdb8164103e637f660f1a7b7207882a764ab1bc))


### Bug Fixes

* make backup import dialogs scrollable ([#28](https://github.com/lattemacchiato/soundboard/issues/28)) ([1dde466](https://github.com/lattemacchiato/soundboard/commit/1dde46671e3d5965446645b23326e81c99e8c95e))
* **release:** deduplicate Fastlane changelog entries ([0821939](https://github.com/lattemacchiato/soundboard/commit/08219395f8aff6b3743fec292529bc63b2b36a01))
* **release:** deduplicate Fastlane changelog entries ([1d95de3](https://github.com/lattemacchiato/soundboard/commit/1d95de3e02cb24a2d9dacde4d31df653c080c136))

## [1.4.0](https://github.com/lattemacchiato/soundboard/compare/v1.3.1...v1.4.0) (2026-11-20)


### Features

* allow multiple sound tiles referencing the same audio ([5b6a617](https://github.com/lattemacchiato/soundboard/commit/5b6a6176e9ded13a98b55ce4599fbd090a6b91ec))
* allow multiple sound tiles referencing the same audio ([934eb8b](https://github.com/lattemacchiato/soundboard/commit/934eb8b741fe1a56a173c8c08ff470f5c104835f))
* blink sound tiles during manual fades ([0c27e78](https://github.com/lattemacchiato/soundboard/commit/0c27e78355207f80b635f2c3a78060e23c1e1fa1))
* support local external storage for ZIP restore ([0b55749](https://github.com/lattemacchiato/soundboard/commit/0b55749a9593d373a9e298ee3f4e7f71e2c6866b))


### Bug Fixes

* filter unsupported files from folder playback ([5c4d74c](https://github.com/lattemacchiato/soundboard/commit/5c4d74ca97384985de2dfadf2081c67d8b7745ef))
* filter unsupported files from folder playback ([ee8f28f](https://github.com/lattemacchiato/soundboard/commit/ee8f28f4a020344707b959c75e9e1bb227a94b2d))
* preserve folder names and reuse existing SAF folders ([4ea91d5](https://github.com/lattemacchiato/soundboard/commit/4ea91d5a29456986128c1a92d9fcee159c8b0634))
* preserve folder names and reuse existing SAF folders ([35701ed](https://github.com/lattemacchiato/soundboard/commit/35701ed617d811298a9ef93271b3ec1fd80eeda8))

## [1.3.1](https://github.com/lattemacchiato/soundboard/compare/v1.3.0...v1.3.1) (2026-11-09)


### Bug Fixes

* **backup:** support folder sounds in full backup and restore ([3db4ae4](https://github.com/lattemacchiato/soundboard/commit/3db4ae4d2fc82aac6d1023b1dce6fdee72f52ab0))

## [1.3.0](https://github.com/lattemacchiato/soundboard/compare/v1.2.0...v1.3.0) (2026-11-08)


### Features

* add per-sound playback segments ([af74654](https://github.com/lattemacchiato/soundboard/commit/af74654868082c775ce3dae5ac6a442b2cc8323d))
* explain notification permission and expose settings ([627b37a](https://github.com/lattemacchiato/soundboard/commit/627b37a520c5cbdacf623b183e902e1082876913))
* explain notification permission and expose settings ([c0ad858](https://github.com/lattemacchiato/soundboard/commit/c0ad858715ae3c5cea173edfab6f1e1c429f85fc))
* show per-sound tap behavior indicator ([ae1f481](https://github.com/lattemacchiato/soundboard/commit/ae1f481695e50c75866afa633f8c0282904b8005))
* show per-sound tap behavior indicators ([4a438db](https://github.com/lattemacchiato/soundboard/commit/4a438db0d9c7356c5f3b01b1fb9bd1b1912f7816))


### Bug Fixes

* correct screenshot file permissions ([ef4d4e8](https://github.com/lattemacchiato/soundboard/commit/ef4d4e8a449fcce0d74a0f00a9edef5c31818d2c))
* replace deprecated Material 3 menu anchor API ([9408105](https://github.com/lattemacchiato/soundboard/commit/9408105cea218fbe475a9e8ce6cac8293b350bfb))
* replace deprecated Material 3 menu anchor API ([4700bce](https://github.com/lattemacchiato/soundboard/commit/4700bce380d1144b21078325b1222ca87bcd149e))

## [1.2.0](https://github.com/lattemacchiato/soundboard/compare/v1.1.1...v1.2.0) (2026-11-07)


### Features

* add folder picker and persistent folder tiles ([3f183ea](https://github.com/lattemacchiato/soundboard/commit/3f183ea99c3f0ce894fe5da415eab7a6672201b8))
* add folder playback with alphabetical and shuffle modes ([19e4aec](https://github.com/lattemacchiato/soundboard/commit/19e4aecfd9152828d3ddd24379385a1573b55d14))
* extend sound model for folder playback ([a8586b7](https://github.com/lattemacchiato/soundboard/commit/a8586b7a524a44ed9549715a8b5b415fe29fefd8))
* implement basic folder playlist playback ([652b615](https://github.com/lattemacchiato/soundboard/commit/652b6154146f1fe7adc49c9762859ddb513fc527))
* simplify playback controls in performance lock mode ([d6a575f](https://github.com/lattemacchiato/soundboard/commit/d6a575f8e9250431392546b595bc94ff6d30145e))

## [1.1.1](https://github.com/lattemacchiato/soundboard/compare/v1.1.0...v1.1.1) (2026-10-31)


### Bug Fixes

* **ci:** use separate release pull requests ([dc2c96b](https://github.com/lattemacchiato/soundboard/commit/dc2c96b211b674746ca0c46e4ad7fe5199a4f824))
* **ci:** use separate release pull requests ([4b22bc2](https://github.com/lattemacchiato/soundboard/commit/4b22bc2c757f3423514f0bca361fb0fb4bcab54e))

## [1.1.0](https://github.com/lattemacchiato/soundboard/compare/v1.0.0...v1.1.0) (2026-10-31)


### Features

* add configurable sound button size with per-board overrides ([69f53a6](https://github.com/lattemacchiato/soundboard/commit/69f53a6388ec803ca12b21955ffb2b44493a0835))
* add global default loop setting for new sounds ([fe2ac15](https://github.com/lattemacchiato/soundboard/commit/fe2ac15b6613682d95e6cb5e31663e620c63370c))
* improve board navigation and selection UX ([43660d0](https://github.com/lattemacchiato/soundboard/commit/43660d0fd2fceb1e90d58f6652df8a7bee6119f2))
* improve theme settings layout ([aaf6100](https://github.com/lattemacchiato/soundboard/commit/aaf61005b500a522e1eaa9ff001842e64e8059f0))
* move backup and restore to navigation drawer ([7b2d34b](https://github.com/lattemacchiato/soundboard/commit/7b2d34b82ce3804537a54c506d0cf5b551852c92))
* move sound edit and delete actions to sheet header ([31fd9c2](https://github.com/lattemacchiato/soundboard/commit/31fd9c232e6dde1d675ec5c9ceb96ee827322099))
* show loop indicator on sound rows ([2f586df](https://github.com/lattemacchiato/soundboard/commit/2f586df47e112e131ae2c84d46ea444fb09563b7))
* streamline board management UI and deletion navigation ([4490589](https://github.com/lattemacchiato/soundboard/commit/449058933f8d852fbbc07c4e536748d65c32032c))
* unify about and licenses back navigation ([b006137](https://github.com/lattemacchiato/soundboard/commit/b0061370066ceb4e9d75a752f4fe6e565e9527b1))


### Bug Fixes

* accept restored audio file URIs in configuration backups ([63264b9](https://github.com/lattemacchiato/soundboard/commit/63264b986ed51a23dc6dd4d510211b0802a20784))

## 1.0.0

First Soundboard NG release, based on Soundboard by 508.dev.

- Multiple soundboards and performance lock mode
- Play/pause, restart, looping, independent volume and configurable fades
- Individual tap behaviour and optional simultaneous playback
- JSON and portable ZIP backup and restore
- System, light and dark themes
- Improved navigation and safe exit confirmation
- Rebranded app and launcher icon
