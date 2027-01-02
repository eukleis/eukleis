# Code conventions

## Where tests go

The test folders mirror the source folders. The tests of `Sha256.kt` in `hashes/src/commonMain/kotlin/dev/eukleis/hashes/` are in `Sha256Test.kt` in `hashes/src/commonTest/kotlin/dev/eukleis/hashes/`. A source file in a folder below that one gets its test file in the folder of the same name.

Classes that share their behaviour, such as the numbers and the curves of `curves`, share their tests too: an abstract test class holds them, and each class has a test class that extends it.

A test is in `commonTest` and runs on every target, unless it needs something that only some platforms have, such as reflection, or takes too long for all of them.

[Test vectors](test-vectors.md) says how a test reads a published vector file.

## Code that handles secrets

A secret is a private key, the key of a cipher or of HMAC, the nonce of a signature, a key stream, a shared secret, or the plaintext of a cipher. The length of a message is not a secret. No branch and no memory address may depend on a secret, except for those that `constanttime/accepted.supp` lists with a reason. Copies of secrets should not stay in memory. These rules follow from that:

- **In Kotlin, get a mask for a secret condition from `maskOf` in `core`.** The compiler knows that `-condition` has only two values, and it has turned such a mask into a branch. It has done the same with a product of a secret bit and a constant, so use a mask there too. The functions for hex text make their own masks, and the constant-time check covers them.
- **Return 1 or 0 when the answer is a secret, and not a `Boolean`.** The caller passes the number to `maskOf` or to `setToIf`, and needs no branch. `ModularInteger` does this. Return a `Boolean` only when the answer may show, as with `equalBytes`: the caller of `decrypt` learns whether the tag was right.
- **Read an array of the caller once when all steps have to work with the same bytes.** Another thread can change the array during the call. If the nonce of a signature came from one read of the message and the signature from another, two signatures could share a nonce, and that gives the private key away. `EcdsaSigning.kt`, `Schnorr.kt`, `Signing.kt` of the Edwards curves, `Aead.kt` and `DecapsulationKey.kt` make one copy and use only that. A test with `whileAnotherThreadWrites` of `testkit` covers this.
- **Check the arguments, and allocate arrays as long as the message, before you compute a secret.** Both can throw, and then the code that overwrites the secret does not run. So `sharedSecret` decodes the public key before it reads the private key, and `Aead` allocates the result before the algorithm makes its key stream.
- **Overwrite each array and object that holds a secret after its last use.** Use `finally` when a call before that point can throw because of an argument. `hkdfSha256` needs it, because `hkdfSha256Expand` checks the length after the first step has computed a key. The keys in private keys and cipher objects are an exception: they stay in memory as long as the object. [What the C code clears](building.md#what-the-c-code-clears) names the copies that Kotlin code cannot overwrite.
- **Put `VariableTime` into the name of a function that a caller could use for secrets by mistake, when its time depends on its arguments.** Such a function has a counterpart for secrets, as `multiplyAndAddVariableTime` has `multiply`, unless no secret ever needs it, as with `sampleUniformVariableTime` of `pq`. Only call it with public numbers. `VariableTimeMultiplicationTest` finds the functions of `curves` by this name, and fails when code that gets a private key can reach one. It also fails when a new file has such a function, until you add the file to its list.

Tests of results do not notice when code breaks one of the first two rules or stops overwriting a secret. So add these for new code:

- a case in `Cases.kt` of the `constanttime` module, for the [check of the machine code](building.md#secrets-in-the-machine-code)
- a clearing test. On the JVM, it reads the private fields with `nonZeroElements` of `testkit`, as `BlockwiseSha256ClearingTest` does. A class that exists only for JS needs its own test there, as `KeccakStateClearingTest` in `hashes`. A secret in a local variable of a function needs another way. `HeapDump` of `testkit` finds the arrays that a function left on the heap of the JVM. In the tests of `curves`, `RecordingCurve` keeps the numbers that a function makes. For C code, add the function to the tests that [What the C code clears](building.md#what-the-c-code-clears) names.

## Which exceptions a function declares

A public function or constructor that needs no opt-in carries `@Throws` for every exception that its KDoc names. The helpers behind `InternalEukleisApi` are for the other modules of Eukleis and do not carry it. Kotlin/Native ends a Swift or Objective-C program when a function throws an exception that it does not declare, and with `@Throws` the caller gets an error to catch. Kotlin and Java callers see no difference, because the exceptions are unchecked.

The files under `api/` do not show `@Throws`, so `checkKotlinAbi` does not notice when one goes missing. The class files do show it. `OptInTest` in `core` and the `DeclaredExceptionsTest` of `hashes`, of `ciphers` and of `pq` read the declared exceptions from them.

## Adding an algorithm

`check` notices a forgotten API file and a forgotten row in `vectors/SOURCES.md`, and in `hashes` a function that is not in the list of `DeclaredExceptionsTest`. Nothing notices when another step is missing:

1. Put the published test vectors and their origin into `vectors/`, and name the files in the build script of the module. [Test vectors](test-vectors.md) gives the details.
2. Write the tests of the public functions: the published results, lengths around the ends of the blocks, input in parts, arguments that the functions refuse, calls after `digest()`, copies, and the arrays of the caller, which stay as they are. `Sha512Test` and `AeadTest` are examples.
3. If the code counts the bytes of a message, test a message of more than 2 GiB on the JVM, as `Sha512LongMessageTest` does. The number of bytes does not fit in an `Int` there. SHA-3 counts no bytes.
4. Test each public constant that the code itself does not use, such as `Sha512.OUTPUT_SIZE`. The files under `api/` do not show its value.
5. Write the clearing tests and the case in `Cases.kt` that [Code that handles secrets](#code-that-handles-secrets) asks for. Variants that share their code need one case: `sha3_256` stands for the other sizes of SHA-3 and for `keccak256`.
6. Add `@Throws`, and run `./gradlew updateKotlinAbi`.
7. Add the functions to the `benchmarks` module, and the results to the page of the module in `docs/`.
8. Add the name to the lists of algorithms in `README.md`, on the page of the module, and in the description in its build script.

A new module also needs its line in `settings.gradle.kts`, in the `kover` list of the root build script, and in the build scripts of `bundle`, `constanttime` and `benchmarks`.
