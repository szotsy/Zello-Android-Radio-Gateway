# Orfeusz Gateway – Release publishing process

This document describes the actual GitHub Actions release pipeline.

## Prepare a release

1. Set the Android app's intended `versionName` and `versionCode`.
2. Verify the app locally and complete the device tests.
3. Create the version tag in `MAJOR.MINOR.PATCH` format (for example `1.11.1`).
4. Prepare the complete source archive named exactly `Orfeusz.Gateway_Source_v<TAG>.zip`.
5. Prepare multilingual plain-text release notes named exactly `RELEASE_NOTES_<TAG>.txt`.
6. The notes file may be attached as a separate Release asset (preferred) or included in the source ZIP. Do not omit it.

## Publish the GitHub Release

1. Create a GitHub Release for the exact version tag.
2. Attach the matching source ZIP and release notes TXT.
3. Publish as either a stable release or a Pre-release. Both are supported.
4. Do not upload a manually built APK. The signed-release workflow builds it from the source ZIP, signs it, verifies it and uploads the versioned APK plus checksum.

## Automatic build and recovery

The `Build signed Android release` workflow has three entry paths:

- `release: published`: starts a build when a stable release or Pre-release is published.
- Scheduled safety scan (every 10 minutes): searches published releases, including Pre-releases, for a matching source ZIP without its versioned APK. This recovers a missed or delayed GitHub release event.
- `workflow_dispatch`: manual recovery or intentional rebuild using the exact release tag.

The scheduled scan only selects releases that already contain `Orfeusz.Gateway_Source_v<TAG>.zip` and do not yet contain `Orfeusz.Gateway_v<TAG>.apk`. If no release is waiting, it exits successfully without building. The release-event path skips a duplicate build if the APK already exists.

The workflow then:

1. Downloads and validates the source ZIP.
2. Finds the matching release notes file, formats its language sections and updates the GitHub Release description.
3. Builds the unsigned Android Release APK.
4. Aligns, signs and verifies the APK.
5. Uploads `Orfeusz.Gateway_v<TAG>.apk` and its `.sha256` checksum to the same Release.

## Follow-up automation

After a successful signed build, `Update USB-UART list from published Release` runs through the `workflow_run` event. It reads the APK from the completed release build and updates the central USB-UART compatibility data. It is a post-build task; it does not compile the Android app.

## Final verification

- Confirm `Build signed Android release` completed successfully.
- Confirm the Release contains the source ZIP, release notes TXT, versioned signed APK and matching checksum.
- Confirm the release description contains the formatted multilingual sections.
- Confirm the USB-UART follow-up workflow completed successfully.

## Manual recovery

Open **Actions → Build signed Android release → Run workflow**, enter the exact tag (for example `1.11.1`), and start the workflow. This is a recovery path, not the normal release procedure.
