# Preset Manager — V1.0 Beta

An unofficial RuneLite plugin for activity-specific plugin presets. Switch between bossing, skilling and other setups without intentionally changing unrelated plugins.

**Development beta — not yet approved or distributed through RuneLite Plugin Hub.**

## Features

- Named presets with tags, search, duplication and expandable cards.
- Search installed/loaded plugins and manage selections in a separate quick-removal list.
- Enable selected plugins with a preset switch; turning it off restores plugins enabled by that preset.
- Conflict checks, activation rollback and persistent recovery information.
- Boss Library with a limited, searchable boss, raid and monster catalog, editorial plugin suggestions and OSRS Wiki access.
- Advanced selective configuration snapshots and JSON import/export.

## Try the beta

Use a separate development profile or back up your RuneLite configuration first. Install Java 17 and a compatible Gradle version (the Windows development environment has used Gradle 9.6.0).

```sh
git clone https://github.com/SpockDevelopmet/runelite-preset-manager.git
cd runelite-preset-manager
gradle clean build
gradle runDev
```

Do not skip failing tests. This source build is not a Plugin Hub installation.

## Testing

Create a preset with two disabled, non-conflicting plugins. Save it, enable it, verify both plugins activate, then disable it and verify their previous states return. Confirm unrelated plugins remain unchanged. Test search, quick removal, Wiki links and recovery after restarting with a preset active. Report reproducible issues through GitHub Issues, including the RuneLite version and commit, with sensitive information removed.

## Limitations

The catalog is not exhaustive. Recommendations are editorial and do not automatically install plugins. Loaded-plugin detection does not guarantee installation status. Recovery after restart requires explicit restoration. Activation and recovery need further end-to-end testing. The newest UI and Wiki changes have not yet been independently validated. Only import trusted files; exports may contain sensitive configuration values.

The RuneLite dependency currently follows latest.release; pinning and compatibility review remain pending. No open-source license has been selected yet. All rights reserved pending a license decision.

## Artwork

Original 16px equipment-grid navigation icon; in-game item sprites are supplied by RuneLite. Not affiliated with Jagex or RuneLite.
