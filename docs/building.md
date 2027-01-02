# Building

You need JDK 17 or newer. Apple targets also need a Mac with Apple silicon and Xcode.

```sh
./gradlew check             # compiles and tests every target your machine supports
./gradlew updateKotlinAbi   # rewrites the API files; run it after you change the public API on purpose
./gradlew :koverHtmlReport  # writes the coverage report to build/reports/kover/html/index.html
```

To see what would be published, run `./gradlew publishToMavenLocal`.

[Kover](https://github.com/Kotlin/kotlinx-kover) measures coverage from the JVM tests only. The coverage report merges `core`, `hashes`, `curves`, `ciphers` and `pq`.

## Static analysis

`check` runs [detekt](https://detekt.dev) on all Kotlin code, build scripts included, and fails on every finding. The reports are in `build/reports/detekt` of each module. To run detekt on the shared and the JVM code of one module, for example `curves`:

```sh
./gradlew :curves:detektMainJvm :curves:detektTestJvm
```

`config/detekt/detekt.yml` lists the differences from the default rules, with reasons. When a rule is wrong about a single place, put `@Suppress("NameOfTheRule")` there. Some rules, such as the one against `!!`, need the types of expressions. detekt knows these only for code that the JVM target compiles. In code for JS, Wasm and native targets alone, it skips those rules.

detekt does not know which values are secret, so it checks none of the [rules for secrets](conventions.md#code-that-handles-secrets).

The version is an alpha release of detekt 2. The last stable version, 1.23.8, is older than Kotlin 2.5.

## Benchmarks

The `benchmarks` module measures the hash functions, the three ciphers, the arithmetic of the curves, the multiplications of points, signing and verifying with ECDSA, Schnorr and Ed25519, X25519, and ML-KEM. `check` compiles it and does not run it. Each command below runs it on one target. Run them one at a time, because two at once slow each other down.

```sh
./gradlew :benchmarks:jvmRun
./gradlew :benchmarks:jsNodeProductionRun
./gradlew :benchmarks:wasmJsNodeProductionRun
./gradlew :benchmarks:runReleaseExecutableMacosArm64
./gradlew :benchmarks:runReleaseExecutableLinuxX64
```

Each line of the output gives the fastest of 100 samples and their median. Compare the fastest samples: other work on the computer makes a sample slower and never faster. A median far above the fastest sample means that the computer was busy.

## Secrets in the machine code

The `constanttime` module checks that no branch and no memory address in the machine code depends on a secret. A test of a result cannot notice that, and a new compiler version can turn harmless source code into such a branch.

The program of the module runs the code that handles secrets, such as signing and encrypting. Its secrets are in memory that Valgrind takes for uninitialised. Valgrind follows this memory through the program and reports each branch and each address that depends on it. CI runs the check on Linux x64 and arm64, after the tests. The commands below are for x64. For arm64, replace `LinuxX64` with `LinuxArm64` and `linuxX64` with `linuxArm64`. The first command works on a Mac too. The second one needs Linux, with Valgrind and the debug symbols of glibc. Those are the packages `valgrind` and `libc6-dbg` on Debian and Ubuntu.

```sh
./gradlew :constanttime:linkReleaseExecutableLinuxX64
constanttime/check.sh constanttime/build/bin/linuxX64/releaseExecutable/constanttime.kexe
```

`check.sh` runs each case twice. The second run is a control, with a branch that depends on the last byte of the result. When Valgrind does not report that branch, it has lost track of the secrets, and the check fails. In a case with two secrets, the control does not show that Valgrind has followed both.

`constanttime/accepted.supp` lists the branches and addresses that may depend on a secret, such as the branch after the comparison of a tag. A comment says why they show no secret. An entry with `src:` names a line of the source code. When you move such a line, the check fails and prints the new number for the entry. It can fail on only one of the two processors, because the compiler makes different branches for them. An entry that Valgrind needs on neither causes no failure, so a wrong number in it goes unnoticed: after you move such a line, compare the number in the entry yourself. After you add code that handles a secret, add a case to `Cases.kt`.

`Aes256Gcm` runs C code or Kotlin code, depending on the processor. Each of the two has cases of its own. The cases for the C code need a processor with AES instructions. `ChaCha20Poly1305` has cases for the Kotlin code, and for the C code with and without AVX2.

SHA-256 has cases for its C code only on arm64. Valgrind 3.22 does not know the SHA-256 instructions of x64, and tells the program that the processor has none. So `sha256`, HMAC and HKDF run the Kotlin code under Valgrind on x64. The C code for x64 was read once as machine code: its branches depend on the length of the message, and on nothing else.

The check covers what the Kotlin/Native compiler makes for Linux, for the inputs of the cases. It does not notice:

- a branch or an address in the code for the JVM, JS, Wasm and Apple systems
- an instruction that takes longer for some numbers than for others
- some branches that depend on whether a private key or a nonce is below n. Valgrind knows one bit of these numbers, which proves that they are. So it can miss a comparison of the first four bytes, as one number, with those of n

## Secrets in the time of a call

The `benchmarks` module can also measure whether the time of a function depends on its secret. That covers two things that the check with Valgrind does not notice: the code for the JVM, and an instruction that takes longer for some numbers. `check` and CI do not run this measurement, because other work on the computer hides small differences. The first command below runs it on the JVM. The other two are for Linux on x64.

```sh
./gradlew :benchmarks:jvmRun --args=timing
./gradlew :benchmarks:linkReleaseExecutableLinuxX64
benchmarks/build/bin/linuxX64/releaseExecutable/benchmarks.kexe timing
```

A run takes about two minutes, with 10 seconds for each function. A number after `timing` gives another time in seconds, as in `--args="timing 60"`. More time finds smaller differences.

The program calls ECDSA and ECDH on both curves, Schnorr signing, and AES-256-GCM. Each function gets a fixed secret and a new random one, right after each other, thousands of times. The fixed private key is 1, and the fixed AES key and plaintext are zeros, because such numbers differ the most from random ones. For `decrypt`, the program compares two wrong tags: one is wrong in its first byte, and the other in its last byte.

The first line of the output is a control: a decryption whose comparison of the tag stops at the first wrong byte. When the program does not notice this, it ends with an error. Then run it again, with less other work on the computer. On an Apple M5 Pro the difference is only about 0.3 ns, and 1 of 5 runs did not notice it.

Each line says `same` or `DIFFERENT`, and gives the average difference. `same` means that the program found no difference larger than about the number after `±`. After a `DIFFERENT`, run the program again. A true difference shows up each time, and its z grows with the time. The KDoc of `compareTimes` describes the test.

On an Apple M5 Pro with JDK 21, three functions are `DIFFERENT`:

| Function | Fixed secret | Average difference |
|---|---|---|
| ECDH on secp256k1 | the private key 1 | 0.4 µs |
| ECDH on P-256 | the private key 1 | 0.1 to 0.2 µs |
| AES-256-GCM `encrypt` | a key and a plaintext of zeros | 0.2 to 0.5 ns |

The processor causes these differences, not a branch or an address in the code. In an experiment with a changed copy of the program, they disappeared when the data-independent timing (DIT) of the processor was on. Eukleis does not turn it on. In another experiment, the fixed secret was a random number, and no function showed a difference.

## C code

On native targets, the ciphers and SHA-256 call C code. `aes.h` and `chacha.h` are in `ciphers/src/nativeInterop/cinterop`, and `sha256.h` is in the same folder of `hashes`. `aes.h` and `sha256.h` use the instructions of the processor for AES and SHA-256, and `chacha.h` its vectors. Each is one file for x64 and arm64, and the Kotlin/Native compiler builds it. There is nothing else to install.

The compiler builds C for Apple targets only on a Mac. So on Linux, `check` leaves out the Apple targets of `hashes`, `ciphers` and `testkit`, and of the modules that depend on them. It takes their public API from the other targets. A published module that has no C code and depends on one with C code needs the line in `curves/gradle.properties` for that.

`aes.def`, `chacha.def` and `sha256.def` hold the functions that Kotlin calls. Kotlin cannot make a C function `internal`, so a program that uses `ciphers` or `hashes` can call them too. Their packages start with `dev.eukleis.ciphers.internal` and `dev.eukleis.hashes.internal`, and they can change in every version. The files under `api/` do not list them, so `check` does not notice a new one. Put every other function into a header, where Kotlin does not see it. A function that only tests need goes into a `.def` file in the folder `src/nativeTest/cinterop` of the module.

### What the C code clears

The C code leaves copies of secrets on the stack and in the registers of the processor: keys, key stream, text, and the state of a hash. So each function in the three `.def` files that gets a secret ends with `clear_stack`. It sets that part of the stack to zero, and every register that a function may change. The size of that part is a number in the code. A new compiler version or a larger function can need more.

`HardwareAesGcmClearingTest`, `VectorChaChaPoly1305ClearingTest` and `HardwareSha256ClearingTest` notice that. They call each function with several random keys or messages, and compare what it leaves on the stack and in the vector registers. A byte that changes with the key or the message fails the test. `Leftovers.kt` of `testkit` reads these bytes. The tests run in debug programs, which use more of the stack than release programs. When you add a function that gets a secret, add it to these tests.

Kotlin code cannot do this. It overwrites its arrays of keys and key stream after use, but copies can stay on the stack and in registers. On the JVM, JS and Wasm, all code is Kotlin, with two exceptions. `Aes256Gcm` calls [the cipher of Android](ciphers.md#the-cipher-of-android) for many messages from Android 11 on, and `Sha256` calls [the SHA-256 of the JDK or of Android](hashes.md#which-code-computes-sha-256). On native targets, `curves`, `pq` and the rest of `hashes` are Kotlin. So are the code around the C functions, and `Aes256Gcm` and `Sha256` on a processor without the instructions. On every target, a cipher object keeps its key in memory, and nothing overwrites the key when the object is no longer used.

## Android

Android apps use the artifact for the JVM. From Android 11 on, two classes call the system: `AndroidAesGcm` its cipher, and `MessageDigestSha256` its SHA-256. CI has no Android. So the tests of these classes run on the JVM, with [Conscrypt](https://github.com/google/conscrypt). That library has the same code as the system, published for the JVM. Only the tests use it.

The tests cannot notice two mistakes. One is in `hardwareAesGcm` and `platformSha256`, which make the objects of these classes on Android: they could make none, or make them for the wrong version. The other is a difference between that library and the system of a version of Android. So run the tests on Android after a change to this code. Connect a phone or start an emulator, with Android 11 or later:

```sh
ANDROID_HOME=<folder of the Android SDK> testkit/test-on-android.sh
```

The script runs the tests of `Aes256Gcm` and of SHA-256 in a process of its own, without an app. Run it on Android 15 or earlier and on Android 16 or later, because long messages of `Aes256Gcm` take [different ways](ciphers.md#the-cipher-of-android) there. Three tests of `AndroidAesGcmTest` and one of `PlatformSha256Test` read a heap dump of HotSpot. On Android they end at once, and count as passed.

## API files

Each published module keeps its public API in `api/`. `check` compares the code with those API files and fails if they differ. After you change the public API on purpose, run `updateKotlinAbi` and commit the API files.

The API files leave out declarations that carry `@InternalEukleisApi`. A helper for the other modules that lacks the annotation therefore appears in the API files, and `check` fails until someone adds the annotation or accepts the helper as public API.

## npm lock files

`kotlin-js-store/` holds the npm lock files for the JS and Wasm test tooling. Commit it when the build changes it. The lock files contain `eukleis.version`, so after you change it in `gradle.properties`, run `./gradlew kotlinUpgradePackageLock kotlinWasmUpgradePackageLock`.

## Dependency checksums

Gradle checks every dependency and plugin file it downloads against the SHA-256 checksums in `gradle/verification-metadata.xml`, and the build fails on a mismatch or a missing checksum. Two kinds of download are outside that check. The lock files in `kotlin-js-store/` pin the npm packages for the JS and Wasm tests. The Kotlin/Native compiler downloads its LLVM and sysroot archives from download.jetbrains.com itself, and Gradle does not check those.

After you change a dependency or a plugin version, record the new checksums and review the diff:

```sh
GRADLE_USER_HOME="$(mktemp -d)" ./gradlew --no-daemon --write-verification-metadata sha256 check
```

Gradle records only the files it downloads on your machine. So the command starts with an empty cache. With your normal cache, Gradle can leave out a file that another project has already downloaded, and the build then fails in CI. The Kotlin/Native and Node.js archives differ between macOS and Linux, so add the checksum for the other host by hand, next to the one Gradle wrote.
