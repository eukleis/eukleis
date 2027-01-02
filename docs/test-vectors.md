# Test vectors

`vectors/` holds copies of published test vectors from Project Wycheproof, NIST CAVP, NIST ACVP, the Keccak Team, BIP-340, tiny-secp256k1, the Community Cryptography Test Vectors, ed25519-speccheck, six RFCs and an Internet-Draft. [`vectors/SOURCES.md`](../vectors/SOURCES.md) lists the origin, the licence, the SHA-256 and the number of test cases of each file. `./gradlew check` fails when a file and that list differ.

To add a vector file, put the published copy under `vectors/` and add its row to `vectors/SOURCES.md`. The last section of that file gives the steps.

## Choosing the files of a module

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
    jsonLists("tinySecp256k1Ecdsa", "tiny-secp256k1/ecdsa.json") {
        where("list", "valid")
    }
}
```

The first argument is the name of a property that the `generateTestVectors` task writes for `commonTest`, in the package `dev.eukleis.<module>`. The second argument is the path of the file under `vectors/`. A `where` line keeps the cases that have one of its values under that name, and a case must pass every `where` line. `gcmDecrypt256.rsp` has 7,875 cases, and the two lines above keep 375 of them. For a JSON list, such as the `flags` of a Wycheproof case, a `where` line keeps the cases whose list has one of the values as an element. To accept several values for one name, give them in one line, as in `where("result", "valid", "acceptable")`: a second `where` line for the same name is an error. The build fails when a file has no test case, when none passes its `where` lines, or when a `where` line names a value that no test case has.

`jsonLists` reads a JSON file whose test cases are objects in lists. The path of the list is a value named `list` of each case, such as `valid` or `invalid.sign`. The file can also be one such list itself, whose path is empty. A case does not have the names whose value is `null`.

### Files that are not published

The files in `vectors/` do not cover GHASH alone, the arithmetic below the curves, the sums of points, or the recovery of public keys on P-256 and with the recovery ids 2 and 3. BIP-340 has only 8 signatures with their private key, and RFC 8032 has 5. Six scripts compute more expected results with Python's integers. Each writes CSV files next to it: `ghash.py` the file `ghash.csv`, `modular_arithmetic.py` those whose names start with `modular-`, `curve_points.py` those whose names start with `point-`, `ecdsa.py` those whose names start with `ecdsa-`, `schnorr.py` the file `schnorr-signatures.csv`, and `edwards.py` those whose names start with `edwards-`. After you change a script, run it with Python 3.10 or newer and commit the files that it writes:

```sh
python3 ciphers/src/commonTest/vectors/ghash.py
python3 curves/src/commonTest/vectors/modular_arithmetic.py
python3 curves/src/commonTest/vectors/curve_points.py
python3 curves/src/commonTest/vectors/ecdsa.py
python3 curves/src/commonTest/vectors/schnorr.py
python3 curves/src/commonTest/vectors/edwards.py
```

`ecdsa.py` and `schnorr.py` take the curves from `curve_points.py`, so run them after a change of that script too.

A module reads such a file by setting `file`, as `curves/build.gradle.kts` does. `vectors/SOURCES.md` does not list these files.

## Running a test on every case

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

A case is named `tcId N` in a Wycheproof file and `line N` in a NIST response file, after the line where it starts. In a CSV file it is named after its value in `idColumn`, or `line N` without one. In a file of `jsonLists` it is named after its place, such as `invalid.sign[0]`, or `[0]` when the file is one list. `forEachCase(where = { … })` runs only the cases that the condition selects, and fails when it selects none.

## Reading a case

| Call | Result |
|---|---|
| `case["name"]` | The value as text |
| `case.bytes("name")` | A hex value as a `ByteArray` |
| `case.int("name")` | A decimal value as an `Int` |
| `case.list("name")` | The elements of a JSON list, such as the `flags` of a Wycheproof case |
| `"name" in case` | Whether the case has the name. A word alone on a line of a response file, such as `FAIL`, is a name with an empty value. |

Each call looks for the name in the case first and then in its group. A group holds what its cases share: a bracket line such as `[Keylen = 256]` in a response file, or `keySize` in a Wycheproof file. A member of a nested JSON object has a dotted name, such as `publicKey.wx`.
