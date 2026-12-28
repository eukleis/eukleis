# Eukleis

Pure Kotlin Multiplatform cryptography, with an API modelled on [noble](https://paulmillr.com/noble/). Say "YOO-klice", from Greek *eu* (good) and *kleis* (key).

> **Status:** early development. There is no usable cryptography here yet, and nothing has been audited.

## Modules

| Module | Published as | Planned for v0.1 |
|---|---|---|
| `core` | `dev.eukleis:eukleis-core` | Byte helpers, constant-time comparison, secure random |
| `hashes` | `dev.eukleis:eukleis-hashes` | SHA-256, HMAC-SHA256 |
| `curves` | `dev.eukleis:eukleis-curves` | secp256k1: ECDSA, ECDH, BIP-340 Schnorr |
| `ciphers` | `dev.eukleis:eukleis-ciphers` | AES-256-GCM, ChaCha20-Poly1305, XChaCha20-Poly1305 |
| `bundle` | `dev.eukleis:eukleis` | All of the above in one dependency |
| `testkit` | not published | Test helpers |

Targets: JVM (Android apps use this one too), iOS and macOS on arm64, Linux on x64 and arm64, JS and Wasm.

## Building

You need JDK 17 or newer. Apple targets also need a Mac with Apple silicon and Xcode.

```sh
./gradlew check             # compiles and tests every target your machine supports
./gradlew updateKotlinAbi   # rewrites the API files; run it after you change the public API on purpose
./gradlew :koverHtmlReport  # writes the coverage report to build/reports/kover/html/index.html
```

Each published module keeps its public API in `api/`. `check` compares the code with those API files and fails if they differ. After you change the public API on purpose, run `updateKotlinAbi` and commit the API files.

`kotlin-js-store/` holds the npm lock files for the JS and Wasm test tooling. Commit it when the build changes it. The lock files contain `eukleis.version`, so after you change it in `gradle.properties`, run `./gradlew kotlinUpgradePackageLock kotlinWasmUpgradePackageLock`.

[Kover](https://github.com/Kotlin/kotlinx-kover) measures coverage from the JVM tests only. The coverage report merges `core`, `hashes`, `curves` and `ciphers`.

### Dependency checksums

Gradle checks every dependency and plugin file it downloads against the SHA-256 checksums in `gradle/verification-metadata.xml`, and the build fails on a mismatch or a missing checksum. Two kinds of download are outside that check. The lock files in `kotlin-js-store/` pin the npm packages for the JS and Wasm tests. The Kotlin/Native compiler downloads its LLVM and sysroot archives from download.jetbrains.com itself, and Gradle does not check those.

After you change a dependency or a plugin version, record the new checksums and review the diff:

```sh
./gradlew --write-verification-metadata sha256 check
```

Gradle records only the files it downloads on your machine. The Kotlin/Native and Node.js archives differ between macOS and Linux, so add the checksum for the other host by hand, next to the one Gradle wrote.

To see what would be published, run `./gradlew publishToMavenLocal`.

## Releasing

Pushing a tag such as `v0.1.0` or `v0.1.0-alpha.1` starts the CD workflow. The tag must point to a commit on `main`. The workflow runs the CI jobs, publishes that version to Maven Central, waits until Maven Central has published it, and then creates the GitHub release. The version comes from the tag, not from `gradle.properties`. Maven Central does not let anyone delete or replace a released version.

GitHub rejects a push that moves or deletes a `v*` tag. If the workflow fails before the upload and the fix needs a new commit, release the fix under the next version.

If the publish job fails after the upload, for example because the wait timed out, do not run it again: Maven Central rejects a second upload of the same version. Look up the deployment in the [Central Portal](https://central.sonatype.com/publishing/deployments). If Maven Central published it, create the GitHub release by hand:

```sh
gh release create v0.1.0 --verify-tag --generate-notes
```

Add `--prerelease` for an alpha, beta or rc version.

The workflow reads four secrets from a GitHub environment named `release`:

| Secret | Value |
|---|---|
| `MAVEN_CENTRAL_USERNAME` | User name of a Central Portal user token |
| `MAVEN_CENTRAL_PASSWORD` | Password of that user token |
| `SIGNING_KEY` | Output of `gpg --export-secret-keys --armor <key id>` |
| `SIGNING_KEY_PASSWORD` | Passphrase of the signing key |

## Licence

[MIT](LICENSE). See [NOTICE](NOTICE) for noble's licence.
