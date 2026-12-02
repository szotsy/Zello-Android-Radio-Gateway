# Orfeusz Gateway – Release publishing process

This checklist describes the repository's current release asset convention and the automated stable-download alias.

## Before publishing

1. Build the Android application from the intended source revision.
2. Verify the Gradle `versionName` and `versionCode`; synchronize the in-app version display, README files and release notes.
3. Install the APK on a test device and verify startup, Zello launch/connection status, USB–UART detection, radio receive, PTT/transmit and stop behaviour.
4. Confirm that the release tag uses `MAJOR.MINOR.PATCH` format, for example `1.10.63`.
5. Name the versioned APK exactly `Orfeusz.Gateway_v<TAG>.apk`, for example `Orfeusz.Gateway_v1.10.63.apk`.
6. Prepare the matching release notes. Do not publish an unbuilt, untested or placeholder APK.

## Source archive and GPL compliance

Starting with version 1.10.75, releases are made under GPL-3.0-only. For every
GPL-3.0-only release, prepare a matching source archive named
`Orfeusz.Gateway_Source_v<TAG>.zip`. The archive must contain the complete
Corresponding Source needed to build and modify that APK, including at minimum:

- the Android project source and Gradle wrapper;
- the root `LICENSE` file with the complete GPL-3.0-only text;
- `NOTICE`, `COPYRIGHT.md`, and `THIRD_PARTY_LICENSES.md`;
- the project documentation and any scripts needed to build the application.

Do not rely only on GitHub's automatically generated repository source archive:
the Android project is supplied as a versioned source ZIP release asset and the
release build workflow builds from that archive.

## Publish the GitHub Release

1. Create a GitHub Release using the version tag.
2. Attach the matching source archive `Orfeusz.Gateway_Source_v<TAG>.zip`. A descriptive suffix such as `_ExpandedMonitoring` is also accepted, provided there is exactly one matching versioned source ZIP.
3. Attach the plain-text multilingual release notes file (`RELEASE_NOTES_<TAG>.txt`). If that file is not present, the signed-release workflow also accepts `README_<TAG>.txt` from the source archive. The workflow automatically formats language sections as collapsible GitHub Release sections using `scripts/format_release_notes.py`; do not add `<details>` tags manually to the source TXT file.
4. Publish the release only after confirming both the source archive and APK
   assets are present, correctly named, and correspond to the same source revision.
5. Keep the source archive available alongside the binary for GPL recipients.

## Single APK release asset

Each release contains exactly one signed APK, named `Orfeusz.Gateway.apk`,
plus its matching `Orfeusz.Gateway.apk.sha256` checksum. The version is
identified by the GitHub Release tag and release title; there is no duplicate
versioned APK asset.

The permanent direct download URL is:

`https://github.com/szotsy/Zello-Android-Radio-Gateway/releases/latest/download/Orfeusz.Gateway.apk`

The release workflow builds, signs, verifies and uploads this single APK
directly. No second copy or alias workflow is required.

## Recovery / manual run

If the workflow fails after the release is published, inspect the failed **Build signed Android release** run and correct the reported issue. Then open **Actions → Build signed Android release → Run workflow**, enter the exact release tag (for example `1.10.63`), and run it.

## Final verification

- Confirm the workflow completed successfully.
- Open the release and verify that the single APK and its SHA-256 checksum are attached.
- Download the stable URL and verify its SHA-256 checksum.
- Confirm the release is not marked as a prerelease.

## Important

The stable URL is an alias to the latest published stable GitHub Release; it does not mean that GitHub Pages or the application itself has been rebuilt. A release must contain the single stable-name APK and matching checksum.
