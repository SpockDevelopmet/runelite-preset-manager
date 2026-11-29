# Preset Manager 1.0.0

An unofficial RuneLite plugin for activity-specific plugin presets. Switch between bossing, skilling and other setups without intentionally changing unrelated plugins.

**Initial release. Availability through Plugin Hub is subject to RuneLite review.**

## Features

- Named presets with tags, search, duplication and expandable cards.
- Search installed/loaded plugins and manage selections in a separate quick-removal list.
- Enable selected plugins with a preset switch; turning it off restores plugins enabled by that preset.
- Conflict checks, activation rollback and persistent recovery information.
- Boss Library with a limited, searchable boss, raid and monster catalog, editorial plugin suggestions, authentic encounter artwork and OSRS Wiki access.
- Advanced selective configuration snapshots and JSON import/export.

## Build and run locally

Use a separate development profile or back up your RuneLite configuration first. Install JDK 17 and Gradle 8.14. The plugin targets Java 11 bytecode to match Plugin Hub packaging.

```sh
git clone https://github.com/SpockDevelopmet/runelite-preset-manager.git
cd runelite-preset-manager
gradle --no-daemon clean test build
gradle runDev
```

Do not skip failing tests. This source build is not a Plugin Hub installation.

## Testing

Create a preset with two disabled, non-conflicting plugins. Save it, enable it, verify both plugins activate, then disable it and verify their previous states return. Confirm unrelated plugins remain unchanged. Test search, quick removal, Wiki links and recovery after restarting with a preset active. Report reproducible issues through GitHub Issues, including the RuneLite version and commit, with sensitive information removed.

## Limitations

The catalog is not exhaustive. Recommendations are editorial and do not automatically install plugins. Loaded-plugin detection does not guarantee installation status. Recovery after restart requires explicit restoration. Activation and recovery need further end-to-end testing. The newest UI and Wiki changes have not yet been independently validated. Only import trusted files; exports may contain sensitive configuration values.

The development build follows RuneLite's `latest.release` as recommended by Plugin Hub. The Hub's standard build uses the client version configured in Plugin Hub. Gson is supplied by the RuneLite client. The plugin source code is licensed under [BSD 2-Clause](LICENSE).

## Artwork

Boss Library renders 36px thumbnails and 112px previews from models already loaded through the RuneLite client. Raid and grouped encounter entries use a representative boss from that activity. Wintertodt uses the Howling Snow Storm scenery model.

The plugin ships without game assets. The runtime artwork depicts game assets owned by Jagex Limited. Preset Manager is a third-party project.
