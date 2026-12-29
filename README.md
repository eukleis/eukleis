# Eukleis

Pure Kotlin Multiplatform cryptography, with an API modelled on [noble](https://paulmillr.com/noble/). Say "YOO-klice", from Greek *eu* (good) and *kleis* (key).

> **Status:** early development, and nothing has been audited. SHA-256 and HMAC-SHA256 in `hashes` work, and so does `core`. HKDF-SHA256, `curves` and `ciphers` only declare the API planned for v0.1: each of their functions, and each constructor of a cipher, throws a `NotImplementedError`.

## Modules

| Module | Published as | Planned for v0.1 |
|---|---|---|
| `core` | `dev.eukleis:eukleis-core` | Byte helpers, constant-time comparison, secure random |
| `hashes` | `dev.eukleis:eukleis-hashes` | SHA-256, HMAC-SHA256, HKDF-SHA256 |
| `curves` | `dev.eukleis:eukleis-curves` | secp256k1: ECDSA, ECDH, BIP-340 Schnorr |
| `ciphers` | `dev.eukleis:eukleis-ciphers` | AES-256-GCM, ChaCha20-Poly1305, XChaCha20-Poly1305 |
| `bundle` | `dev.eukleis:eukleis` | All of the above in one dependency |
| `testkit` | not published | Test helpers |

Targets: JVM (Android apps use this one too), iOS and macOS on arm64, Linux on x64 and arm64, JS and Wasm.

## `core`

`core` has four functions for users of the library:

```kotlin
import dev.eukleis.core.bytesToHex
import dev.eukleis.core.equalBytes
import dev.eukleis.core.hexToBytes
import dev.eukleis.core.randomBytes

val key = randomBytes()      // 32 bytes
val nonce = randomBytes(12)
val text = bytesToHex(key)   // 64 lowercase hex digits
check(equalBytes(hexToBytes(text), key))
```

Java code calls them as static methods of `dev.eukleis.core.Bytes`, such as `Bytes.randomBytes()` and `Bytes.bytesToHex(key)`.

| Function | Behaviour |
|---|---|
| `randomBytes(size)` | Bytes from the secure random source of the platform. It throws an `IllegalStateException` when the platform lacks that source or the source fails, and Eukleis puts no other source in its place. |
| `equalBytes(a, b)` | Whether two arrays hold the same bytes. For arrays of one length, the running time does not depend on where they differ. |
| `bytesToHex(bytes)` | Lowercase hex digits. It uses no branch and no table lookup that depends on the bytes. |
| `hexToBytes(hex)` | The bytes for hex digits of either case. It rejects an odd number of characters and any character that is not a hex digit, and its error message gives the position of that character, not the text. |

`randomBytes` reads from one source on each platform:

| Platform | Source |
|---|---|
| JVM and Android | `java.security.SecureRandom` |
| iOS and macOS | `SecRandomCopyBytes` |
| Linux | the `getrandom` system call, which needs Linux 3.17 or newer |
| JS and Wasm, in a browser or in Node.js | `crypto.getRandomValues`, in requests of at most 65,536 bytes. Node.js has `crypto` as a global from version 19 on. |

On the JVM, `SecureRandom` picks the generator from the security configuration of the JVM. The JDK has two fallbacks of its own that `randomBytes` cannot see. With no provider that has a generator, the JDK uses its built-in SHA1PRNG. When it cannot read the configured entropy source, it seeds from thread timing. Both take a changed configuration: a removed provider, or an entropy source that does not exist.

The other public declarations of `core` carry `@InternalEukleisApi`: reads and writes of big-endian and little-endian numbers, and a constant-time select. They exist for the other Eukleis modules and can change in any release. Kotlin code that calls one does not compile unless it opts in to `InternalEukleisApi`. Java source code that calls one does not compile.

## Building

You need JDK 17 or newer. Apple targets also need a Mac with Apple silicon and Xcode.

```sh
./gradlew check             # compiles and tests every target your machine supports
./gradlew updateKotlinAbi   # rewrites the API files; run it after you change the public API on purpose
./gradlew :koverHtmlReport  # writes the coverage report to build/reports/kover/html/index.html
```

Each published module keeps its public API in `api/`. `check` compares the code with those API files and fails if they differ. After you change the public API on purpose, run `updateKotlinAbi` and commit the API files.

The API files leave out declarations that carry `@InternalEukleisApi`. A helper for the other modules that lacks the annotation therefore appears in the API files, and `check` fails until someone adds the annotation or accepts the helper as public API.

`kotlin-js-store/` holds the npm lock files for the JS and Wasm test tooling. Commit it when the build changes it. The lock files contain `eukleis.version`, so after you change it in `gradle.properties`, run `./gradlew kotlinUpgradePackageLock kotlinWasmUpgradePackageLock`.

[Kover](https://github.com/Kotlin/kotlinx-kover) measures coverage from the JVM tests only. The coverage report merges `core`, `hashes`, `curves` and `ciphers`.

### Where tests go

The test folders mirror the source folders. The tests of `Sha256.kt` in `hashes/src/commonMain/kotlin/dev/eukleis/hashes/` are in `Sha256Test.kt` in `hashes/src/commonTest/kotlin/dev/eukleis/hashes/`. A source file in a folder below that one gets its test file in the folder of the same name.

Until a function of `hashes`, `curves` or `ciphers` has its code, its test is a dummy: it calls the function as a user of the library would and expects the `NotImplementedError`. Many dummy tests have to make an object first, through a constructor or a function that is a stub too. A dummy test fails once its function has its code and everything that the test calls before it has its code too. The tests of what the function does replace it then.

### Which exceptions a function declares

A public function or constructor that needs no opt-in carries `@Throws` for every exception that its KDoc names. The helpers behind `InternalEukleisApi` are for the other modules of Eukleis and do not carry it. Kotlin/Native ends a Swift or Objective-C program when a function throws an exception that it does not declare, and with `@Throws` the caller gets an error to catch. Kotlin and Java callers see no difference, because the exceptions are unchecked.

The files under `api/` do not show `@Throws`, so `checkKotlinAbi` does not notice when one goes missing. The class files do show it. `OptInTest` in `core` and `DeclaredExceptionsTest` in `hashes` read the declared exceptions from them.

### Dependency checksums

Gradle checks every dependency and plugin file it downloads against the SHA-256 checksums in `gradle/verification-metadata.xml`, and the build fails on a mismatch or a missing checksum. Two kinds of download are outside that check. The lock files in `kotlin-js-store/` pin the npm packages for the JS and Wasm tests. The Kotlin/Native compiler downloads its LLVM and sysroot archives from download.jetbrains.com itself, and Gradle does not check those.

After you change a dependency or a plugin version, record the new checksums and review the diff:

```sh
./gradlew --write-verification-metadata sha256 check
```

Gradle records only the files it downloads on your machine. The Kotlin/Native and Node.js archives differ between macOS and Linux, so add the checksum for the other host by hand, next to the one Gradle wrote.

To see what would be published, run `./gradlew publishToMavenLocal`.

## Test vectors

`vectors/` holds copies of published test vectors from Project Wycheproof, NIST CAVP, BIP-340 and RFC 4231. [`vectors/SOURCES.md`](vectors/SOURCES.md) lists the origin, the licence, the SHA-256 and the number of test cases of each file. `./gradlew check` fails when a file and that list differ.

Common Kotlin code cannot read a file on every target, so the build converts the vector files to Kotlin. A module lists the files its tests use in its build script:

```kotlin
plugins {
    id("eukleis.library")
    id("eukleis.vectors")
}

testVectors {
    rsp("sha256ShortMsg", "nist-cavp/SHA256ShortMsg.rsp")
    wycheproof("hmacSha256Wycheproof", "wycheproof/hmac_sha256_test.json")
    rsp("aes256GcmDecrypt", "nist-cavp/gcmDecrypt256.rsp") {
        where("IVlen", "96")
        where("Taglen", "128")
    }
    csv("bip340", "bip-340/test-vectors.csv") {
        idColumn = "index"
    }
}
```

The first argument is the name of a property that the `generateTestVectors` task writes for `commonTest`, in the package `dev.eukleis.<module>`. The second argument is the path of the file under `vectors/`. A `where` line keeps the cases that have one of its values under that name, and a case must pass every `where` line. `gcmDecrypt256.rsp` has 7,875 cases, and the two lines above keep 375 of them. For a JSON list, such as the `flags` of a Wycheproof case, a `where` line keeps the cases whose list has one of the values as an element. To accept several values for one name, give them in one line, as in `where("result", "valid", "acceptable")`: a second `where` line for the same name is an error. The build fails when a file has no test case, when none passes its `where` lines, or when a `where` line names a value that no test case has.

A test reads the property and runs on every case. Here `sha256` stands for the function under test:

```kotlin
@Test
fun matchesTheNistShortMessages() {
    sha256ShortMsg.forEachCase { case ->
        val message = case.bytes("Msg").copyOf(case.int("Len") / 8)
        assertContentEquals(case.bytes("MD"), sha256(message))
    }
}
```

`forEachCase` runs every case and then fails once. The failure names the file and lists the first ten failing cases. This example leaves out the second line of each message, where `assertContentEquals` prints both arrays:

```
nist-cavp/SHA256ShortMsg.rsp: 2 of 65 test cases failed
  line 8: Array elements differ at index 0. Expected element <-29>, actual element <85>.
  line 12: Array elements differ at index 0. Expected element <40>, actual element <-63>.
```

A case is named `tcId N` in a Wycheproof file and `line N` in a NIST response file, after the line where it starts. In a CSV file it is named after its value in `idColumn`, or `line N` without one. `forEachCase(where = { … })` runs only the cases that the condition selects, and fails when it selects none.

| Call | Result |
|---|---|
| `case["name"]` | The value as text |
| `case.bytes("name")` | A hex value as a `ByteArray` |
| `case.int("name")` | A decimal value as an `Int` |
| `case.list("name")` | The elements of a JSON list, such as the `flags` of a Wycheproof case |
| `"name" in case` | Whether the case has the name. A word alone on a line of a response file, such as `FAIL`, is a name with an empty value. |

Each call looks for the name in the case first and then in its group. A group holds what its cases share: a bracket line such as `[Keylen = 256]` in a response file, or `keySize` in a Wycheproof file. A member of a nested JSON object has a dotted name, such as `publicKey.wx`.

To add a vector file, put the published copy under `vectors/` and add its row to `vectors/SOURCES.md`. The last section of that file gives the steps.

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
