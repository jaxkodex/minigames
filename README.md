# Minigames

One Android app with a picker and several small offline games: slide puzzle, Minesweeper,
Asteroids and Pipes, a rotate-only pipe puzzle with flow splitting. See [ARCHITECTURE.md](ARCHITECTURE.md) for how the code is split.

## CI

Every pull request to `main`, and every push to it, runs `Android CI`: Lint, Detekt, unit tests
and a debug build. Pull requests get a comment with a link to the debug APK.

Detekt runs on every module with the shared `detekt.yml`. Each module keeps a
`detekt-baseline.xml` of findings that existed before Detekt was added. Fix a finding and
regenerate with `./gradlew detektBaseline`. Do not add new ones.

The Gradle daemon runs on JDK 21 (`gradle/gradle-daemon-jvm.properties`). Detekt 1.23 cannot
parse newer JDK version strings, so do not raise it without upgrading Detekt.

### Repository settings

- Auto-merge and "delete branch on merge" are on. Dependabot PRs are squash-merged once CI passes.
- A ruleset on `main` requires the `build` check and blocks force pushes and deletion.

## Debug signing (optional)

Without a shared debug key, every CI runner signs with a fresh one, so a CI APK will not install
over a local build. To share one key, create a keystore and set `MINIGAMES_DEBUG_KEYSTORE` (or the
Gradle property `minigames.debug.keystore`) locally, and add the base64 of the file as the
`DEBUG_KEYSTORE_BASE64` secret. If the credentials are not the Android defaults, also set
`DEBUG_KEYSTORE_PASSWORD`, `DEBUG_KEY_ALIAS` and `DEBUG_KEY_PASSWORD`.

## Google Play alpha releases

Every push to `main` starts the `Google Play alpha` workflow. It waits 15 minutes so close
commits batch into one release, and a run skips its upload if a newer commit is on `main`. The
latest run builds a signed bundle and submits it to the `alpha` track. A manual run on `main`
skips the wait.

The workflow reads the bundles, APKs and tracks already on Play and picks a version code above
all of them and above the `versionCode` in `app/build.gradle.kts`. That code is passed as
`-PplayVersionCode`. The literal `versionCode` must stay a plain number, because the workflow
reads it from the file. If an old upload used a code Play no longer reports, set the repository
variable `PLAY_VERSION_CODE_FLOOR` to the highest code used and rerun.

### One-time setup

1. Create `pe.net.libre.minigames` in Play Console, finish the app setup, set up the `alpha`
   closed-testing track with testers, and upload a first bundle by hand. The Play API needs an
   existing artifact.
2. Enable the Google Play Android Developer API in a Google Cloud project and create a service
   account. Invite it in Play Console with permission to release to testing tracks for this app.
3. Create a JSON key for the service account and save its contents as the repository secret
   `PLAY_SERVICE_ACCOUNT_JSON`.
4. Create an upload keystore, and keep a backup outside the repo:

   ```bash
   keytool -genkeypair -v -keystore upload.jks -alias upload \
     -keyalg RSA -keysize 2048 -validity 10950
   ```

   Register it as the app's upload key in Play Console (or enroll in Play App Signing with it).
5. Add these repository secrets: `RELEASE_KEYSTORE_BASE64` (`base64 -i upload.jks`),
   `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD`.
6. Add the repository variable `EXPECTED_UPLOAD_CERT_SHA256`, the certificate's SHA-256 from
   `keytool -list -v -keystore upload.jks`. The workflow fails if the bundle is signed with
   anything else.

Until these are set, the workflow fails at its first credentials step.

While the app's Play Console setup is unfinished, Play rejects completed releases with "Only
releases with status draft may be created on draft app". Set the repository variable
`PLAY_RELEASE_STATUS` to `draft` until then. Each run uploads the bundle as a draft that you
roll out by hand in Play Console. Delete the variable when setup is done.
