# Changelog

All notable changes to Soniq App are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow
[SemVer](https://semver.org/). A version is a `vX.Y.Z` git tag; cut one with
`python3 scripts/release.py X.Y.Z` (see README → Releases).

## [Unreleased]

### Added
- Soniq soundwave-play disc brand logo (`docs/logo.svg`) and matching Android
  adaptive + Material You monochrome launcher icons (`ic_launcher_foreground.xml`,
  `ic_launcher_monochrome.xml`).
- Initial Soniq App repository scaffold built on Soniq Base (`:soniq-base`),
  with CI/release workflows, release automation, and generic framework hooks for
  full palette/typography customization, scrubber & mini-player progress styling,
  widget state observers, and Android Auto async provider/podcast browsing.
