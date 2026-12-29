# Building

You need JDK 17 or newer. Apple targets also need a Mac with Apple silicon and Xcode.

```sh
./gradlew check             # compiles and tests every target your machine supports
./gradlew updateKotlinAbi   # rewrites the API files; run it after you change the public API on purpose
./gradlew :koverHtmlReport  # writes the coverage report to build/reports/kover/html/index.html
```

To see what would be published, run `./gradlew publishToMavenLocal`.

[Kover](https://github.com/Kotlin/kotlinx-kover) measures coverage from the JVM tests only. The coverage report merges `core`, `hashes`, `curves` and `ciphers`.

## Benchmarks

The `benchmarks` module measures ChaCha20-Poly1305 and XChaCha20-Poly1305, the arithmetic of the curves, the multiplications of points, and signing and verifying with ECDSA and with Schnorr. `check` compiles it and does not run it. Each command below runs it on one target. Run them one at a time, because two at once slow each other down.

```sh
./gradlew :benchmarks:jvmRun
./gradlew :benchmarks:jsNodeProductionRun
./gradlew :benchmarks:wasmJsNodeProductionRun
./gradlew :benchmarks:runReleaseExecutableMacosArm64
./gradlew :benchmarks:runReleaseExecutableLinuxX64
```

Each line of the output gives the fastest of 100 samples and their median. Compare the fastest samples: other work on the computer makes a sample slower and never faster. A median far above the fastest sample means that the computer was busy.

## API files

Each published module keeps its public API in `api/`. `check` compares the code with those API files and fails if they differ. After you change the public API on purpose, run `updateKotlinAbi` and commit the API files.

The API files leave out declarations that carry `@InternalEukleisApi`. A helper for the other modules that lacks the annotation therefore appears in the API files, and `check` fails until someone adds the annotation or accepts the helper as public API.

## npm lock files

`kotlin-js-store/` holds the npm lock files for the JS and Wasm test tooling. Commit it when the build changes it. The lock files contain `eukleis.version`, so after you change it in `gradle.properties`, run `./gradlew kotlinUpgradePackageLock kotlinWasmUpgradePackageLock`.

## Dependency checksums

Gradle checks every dependency and plugin file it downloads against the SHA-256 checksums in `gradle/verification-metadata.xml`, and the build fails on a mismatch or a missing checksum. Two kinds of download are outside that check. The lock files in `kotlin-js-store/` pin the npm packages for the JS and Wasm tests. The Kotlin/Native compiler downloads its LLVM and sysroot archives from download.jetbrains.com itself, and Gradle does not check those.

After you change a dependency or a plugin version, record the new checksums and review the diff:

```sh
./gradlew --write-verification-metadata sha256 check
```

Gradle records only the files it downloads on your machine. The Kotlin/Native and Node.js archives differ between macOS and Linux, so add the checksum for the other host by hand, next to the one Gradle wrote.
