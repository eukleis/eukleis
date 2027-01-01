# Axiomatic design review of the public API

This page reviews the public API of `core`, `hashes`, `curves` and `ciphers` with Nam P. Suh's axiomatic design. It describes commit `18eed21de57eda5ffa60d7728e71cc7e9040ea5f`. The changes that F2, F6, F8 and F10 propose came after that commit. So did the C code for the ciphers on native targets and the calls to the cipher of Android, and constraint C1 no longer holds for either. `Aes256Gcm` can also take nonces of several sizes since then. The text says so where that matters.

No coupling in the API has to be removed. `core` is uncoupled. `hashes`, `curves`, `ciphers` and the four modules taken together are decoupled, which also satisfies the method. One design is coupled: an object of `Sha256` or `HmacSha256`. It should stay that way, because `digest()` clears the state of the object.

The weak places are the dependencies that the library leaves to its caller. The caller makes the nonce, compares the HMAC tag and turns an ECDH result into a key. A Swift caller also fills in every argument that has a default in Kotlin. The [findings](#findings) propose six changes, one addition for later and some KDoc sentences. Two of the changes cost less before the first release than after it.

`core`, SHA-256 and HMAC-SHA256 have their code, so their part of the review rests on code. HKDF, `curves` and `ciphers` are declared, and their bodies are `TODO()`. Their part rests on signatures and KDoc.

## The method in short

A **functional requirement** (FR) says what the design must do, without naming a solution. A **design parameter** (DP) is what the designer chose to meet an FR. A **constraint** (C) limits every solution. FRs at one level are independent of each other and as few as possible. Constraints need not be independent [1].

The **design matrix** has a row for each FR and a column for each DP. An X means that a change of this DP can change whether this FR is met. A 0 means that the review found no such effect.

The **Independence Axiom** says: keep the FRs independent. The matrix shows whether a design does [1]:

- Uncoupled: each FR has an X only at its own DP. The DPs can be fixed in any order.
- Decoupled: the X marks form a triangle. The design works when the DPs are fixed in the order of the triangle.
- Coupled: every order leaves an X that points back to an earlier FR.

To split an FR into smaller ones, the designer first picks its DP, because the parts depend on that choice. Suh calls this **zigzagging**. A cipher with nonces needs an FR about nonces. A cipher without them would not.

The **Information Axiom** compares designs that pass the first axiom. The best one has the highest probability of meeting its FRs [1].

Suh and Do apply the method to the inside of a program: an object stands for an FR, and its data for a DP [2]. Users of a library see declarations instead. On this page a DP is a public declaration, or a rule that a declaration enforces. An X needs evidence in the code or the KDoc: a call, shared state, a type or a default.

## Needs and constraints

An application needs four things from the library:

- the same results on every platform that it runs on
- results that other implementations accept, such as those of Bitcoin, Ethereum and Nostr
- calls that work from Kotlin, Java and Swift
- no silent loss of security when the caller makes a mistake

| | Constraint | Origin |
|---|---|---|
| C1 | All cryptography is common Kotlin. Only the random source is platform code. | owner's decision |
| C2 | No branch and no table lookup depends on a secret. | owner's decision |
| C3 | Each algorithm follows its published standard. | need |
| C4 | Kotlin, Java and Swift can call the API, and `@Throws` declares each exception that the KDoc names. | owner's decision |
| C5 | The API is modelled on noble. | owner's decision |
| C6 | No function takes a hash function as an argument. | owner's decision |
| C7 | No exception message and no `toString` shows a secret. | KDoc |
| C8 | Another curve, such as secp256r1, can be added and share the code. | owner's decision |

## Level 1: the modules

| | Functional requirement | | Design parameter |
|---|---|---|---|
| FR1 | Give unpredictable bytes, a comparison for secrets and a text form of bytes | DP1 | `core` |
| FR2 | Turn data into a short value: a fingerprint, a tag or a key | DP2 | `hashes` |
| FR3 | Let parties without a shared secret prove who signed a message, and agree on a secret | DP3 | `curves` |
| FR4 | Keep a message secret between holders of one key, and detect a change to it | DP4 | `ciphers` |

| | DP1 | DP2 | DP3 | DP4 |
|---|---|---|---|---|
| FR1 | X | 0 | 0 | 0 |
| FR2 | X | X | 0 | 0 |
| FR3 | X | X | X | 0 |
| FR4 | X | 0 | 0 | X |

**Decoupled.** The order is `core`, `hashes`, then `curves` and `ciphers` in either order. The project can finish `ciphers` before `curves`. A change of `core` can reach every module.

The off-diagonal X marks differ in who joins the two parts:

| X | Reason | Joined by |
|---|---|---|
| FR2, DP1 | `Sha256.digest` writes its result with `writeIntBE`. | the library |
| FR2, DP1 | The check of a received HMAC tag needs `equalBytes`. | the caller |
| FR3, DP1 | `PrivateKey.generate` and the default of `auxRand` call `randomBytes`. | the library, but the caller for `auxRand` in Swift |
| FR3, DP2 | `sign` and `verify` hash the message with SHA-256. | the library |
| FR3, DP2 | The result of `sharedSecret` becomes a key only through a key derivation such as `hkdfSha256`. | the caller |
| FR4, DP1 | The nonce for `encrypt` comes from `randomBytes` or from a protocol. | the caller |

When the library joins the parts, its code fixes the order. When the caller joins them, only the KDoc gives the order. F1, F2, F3 and F6 below come from the rows that name the caller.

`bundle` adds no function. It is packaging and has no row.

## `core`

| | Functional requirement | | Design parameter |
|---|---|---|---|
| FR1.1 | Produce bytes that nobody can predict | DP1.1 | `randomBytes` |
| FR1.2 | Tell whether two secrets are equal, and not where they differ | DP1.2 | `equalBytes` |
| FR1.3 | Write bytes as text and read them back | DP1.3 | `bytesToHex`, `hexToBytes` |

| | DP1.1 | DP1.2 | DP1.3 |
|---|---|---|---|
| FR1.1 | X | 0 | 0 |
| FR1.2 | 0 | X | 0 |
| FR1.3 | 0 | 0 | X |

**Uncoupled.** None of these functions calls another, and they share no state. FR1 is a list of three needs, so `core` is a collection. Java finds the functions on one class, `Bytes`, which does not couple them.

The eight helpers behind `InternalEukleisApi` meet no FR of a caller. They serve the other modules. Kotlin callers need an opt-in for them and Java callers do not see them, but the Swift header lists them. They should leave that header.

## `hashes`

| | Functional requirement | | Design parameter |
|---|---|---|---|
| FR2.1 | Give a fingerprint of a message | DP2.1 | `sha256`, `Sha256` |
| FR2.2 | Let holders of a shared key make and check a tag of a message | DP2.2 | `hmacSha256`, `HmacSha256` |
| FR2.3 | Derive keys for named uses from secret input | DP2.3 | `hkdfSha256`, `hkdfSha256Extract`, `hkdfSha256Expand` |

| | DP2.1 | DP2.2 | DP2.3 |
|---|---|---|---|
| FR2.1 | X | 0 | 0 |
| FR2.2 | X | X | 0 |
| FR2.3 | X | X | X |

**Decoupled.** The order is SHA-256, HMAC, HKDF, which is also the order of implementation.

- FR2.2, DP2.1: an `HmacSha256` object holds two `Sha256` objects.
- FR2.3, DP2.1: the largest `length`, 8,160 bytes, is 255 times the digest size of SHA-256.
- FR2.3, DP2.2: RFC 5869 defines both steps of HKDF with HMAC [5].

The standards set all three, so C3 rules out a design without them.

`hkdfSha256` repeats what its two steps do together. Suh's Theorem 3 calls a design with more DPs than FRs redundant or coupled [1]. The redundancy is useful here, because the single call fixes the order of the steps. The same holds for `sha256` beside `Sha256`.

### An object of `Sha256`

`HmacSha256` has the same three functions and the same matrix.

| | Functional requirement | | Design parameter |
|---|---|---|---|
| FR2.1.1 | Take a message in parts | DP2.1.1 | `update` |
| FR2.1.2 | Return the digest | DP2.1.2 | `digest` |
| FR2.1.3 | Let two messages share a beginning | DP2.1.3 | `copy` |

| | DP2.1.1 | DP2.1.2 | DP2.1.3 |
|---|---|---|---|
| FR2.1.1 | X | X | 0 |
| FR2.1.2 | X | X | 0 |
| FR2.1.3 | X | X | X |

**Coupled**, through the private fields that the functions share.

- FR2.1.1, DP2.1.2: `digest` sets `finished`, and `update` then throws.
- FR2.1.2, DP2.1.1: the digest covers the bytes that `update` got.
- FR2.1.3, DP2.1.1 and DP2.1.2: `copy` takes the state that `update` built, and throws after `digest`.

If `digest` worked on a copy of the state, `update` could go on after it, and the matrix would be decoupled. The state would then stay in memory. In `HmacSha256`, whoever reads that state can make tags under the key. The object also reports each call in the wrong order with an `IllegalStateException`, so no wrong order gives a wrong digest.

## `curves`

| | Functional requirement | | Design parameter |
|---|---|---|---|
| FR3.1 | Create, hold and exchange key pairs | DP3.1 | `Secp256k1.PrivateKey`, `Secp256k1.PublicKey` |
| FR3.2 | Prove who signed a message, in protocols that use ECDSA | DP3.2 | the ECDSA functions and `Secp256k1.Signature` |
| FR3.3 | Prove who signed a message, in protocols that use BIP-340 | DP3.3 | `signSchnorr`, `Secp256k1.XOnlyPublicKey` |
| FR3.4 | Agree on a secret with the holder of another key pair | DP3.4 | `sharedSecret` |

| | DP3.1 | DP3.2 | DP3.3 | DP3.4 |
|---|---|---|---|---|
| FR3.1 | X | 0 | 0 | 0 |
| FR3.2 | X | X | 0 | 0 |
| FR3.3 | X | 0 | X | 0 |
| FR3.4 | X | 0 | 0 | X |

**Decoupled.** The key types come first, and the other three can follow in any order. Each X in the first column has the same reason: the function is a method of a key type.

Two of the zeros needed a closer look:

- FR3.1, DP3.2: `WeierstrassPrivateKey<K, S>` names the signature type `S`, so code for any curve names it even when it only does ECDH. No key function behaves differently because of it.
- FR3.3, DP3.2: one private key signs with both schemes. BIP-340 hashes its nonce with a tag of its own, so that another scheme does not produce the same nonce. For nonces without randomness, it still calls a separate private key for each scheme the most reliable protection [6]. The KDoc does not mention that advice.

### ECDSA

| | Functional requirement | | Design parameter |
|---|---|---|---|
| FR3.2.1 | Sign a message, whichever way the protocol hashes it | DP3.2.1 | `sign`, `signDigest` |
| FR3.2.2 | Exchange signatures as bytes in the formats of the protocols | DP3.2.2 | `toCompact`, `toDer`, `fromCompact`, `fromDer` |
| FR3.2.3 | Accept only one of the two valid forms of a signature | DP3.2.3 | the low-s rule: `requireLowS`, `isLowS`, and the low s of `sign` |
| FR3.2.4 | Say whether the holder of a public key signed a message | DP3.2.4 | `verify`, `verifyDigest` |
| FR3.2.5 | Find the public key of the signer | DP3.2.5 | `recoveryId`, `recoverPublicKey`, `recoverPublicKeyFromDigest` |

| | DP3.2.1 | DP3.2.2 | DP3.2.3 | DP3.2.4 | DP3.2.5 |
|---|---|---|---|---|---|
| FR3.2.1 | X | 0 | 0 | 0 | 0 |
| FR3.2.2 | 0 | X | 0 | 0 | 0 |
| FR3.2.3 | 0 | 0 | X | 0 | 0 |
| FR3.2.4 | 0 | X | X | X | 0 |
| FR3.2.5 | X | X | 0 | 0 | X |

**Decoupled.** Signing, the formats and the low-s rule come first in any order, then verification and recovery.

- FR3.2.4, DP3.2.2: `verify` takes a `Signature`, so received bytes reach it only through `fromCompact` or `fromDer`. A malformed signature therefore throws, and a wrong one gives false. Schnorr verification takes bytes and gives false for both. The difference is worth keeping, because the `Signature` type keeps the two ECDSA formats apart.
- FR3.2.4, DP3.2.3: `requireLowS` is true by default, and `verify` then returns false for a valid signature with a high s.
- FR3.2.5, DP3.2.1: recovery needs the recovery id that `sign` puts into the signature.
- FR3.2.5, DP3.2.2: the byte formats leave the recovery id out, so the caller has to carry it.

For a caller, the order means: agree with the other side on the hash, the format and the low-s rule before you verify. `fromCompact` and `fromDer` accept a high s and leave the decision to `verify`. That keeps the cell FR3.2.2, DP3.2.3 at 0.

A further level would repeat the signatures of `generate`, `fromBytes`, `toBytes` and the Schnorr functions.

## `ciphers`

DP4 is authenticated encryption with nonces. FR4.2 exists because of that choice.

| | Functional requirement | | Design parameter |
|---|---|---|---|
| FR4.1 | Use the algorithm that the other side uses | DP4.1 | `XChaCha20Poly1305`, `ChaCha20Poly1305`, `Aes256Gcm` |
| FR4.2 | Never encrypt two messages under one key and one nonce | DP4.2 | the required `nonce`, and the nonces that the object remembers |
| FR4.3 | Hide a message from everyone without the key | DP4.3 | `encrypt` |
| FR4.4 | Protect data that travels in the clear with the message | DP4.4 | `associatedData` |
| FR4.5 | Return the message if it is authentic, and refuse it otherwise | DP4.5 | `decrypt`, `InvalidCiphertextException` |

| | DP4.1 | DP4.2 | DP4.3 | DP4.4 | DP4.5 |
|---|---|---|---|---|---|
| FR4.1 | X | 0 | 0 | 0 | 0 |
| FR4.2 | X | X | 0 | 0 | 0 |
| FR4.3 | X | X | X | 0 | 0 |
| FR4.4 | X | X | X | X | 0 |
| FR4.5 | X | X | X | X | X |

**Decoupled.** The order is the class, the nonce, `encrypt`, the associated data, `decrypt`.

- FR4.2, DP4.1: the class sets the nonce size, and each new object starts with no remembered nonces. The constructor of `Aes256Gcm` can now take a range of sizes instead, which does not change the matrix.
- FR4.3 and FR4.4, DP4.1: the algorithm of the class encrypts the message and computes the tag.
- FR4.3, DP4.2: a repeated nonce reveals the XOR of two plaintexts, and `encrypt` throws for a nonce that the object remembers.
- FR4.4, DP4.2: after a repeated nonce, an attacker can forge messages.
- FR4.4, DP4.3: the tag that `encrypt` computes covers the associated data.
- FR4.5, DP4.1, DP4.2 and DP4.4: `decrypt` needs the same class, nonce and associated data. The ciphertext holds none of them, so the caller has to carry all three.
- FR4.5, DP4.3: the KDoc defines the input of `decrypt` as the result of `encrypt`.

The 0 at FR4.2, DP4.5 is a choice. `decrypt` does not remember its nonces. If it did, a received message could make a later `encrypt` fail, and the matrix would be coupled. The price is in the KDoc: two parties that share a key must not use the same nonces.

## The Information Axiom

There is no measurement of how often callers of this API succeed, so this page gives no probabilities. It lists what a caller must get right and who reports a mistake.

### The nonce

These two designs both pass the Independence Axiom. In the second, the library makes a random nonce and puts it in front of the ciphertext, as `managedNonce` of noble does [7].

| What must be right | Nonce from the caller, as now | Nonce from the library |
|---|---|---|
| The nonce has the right size | caller, and a mistake throws | library |
| No repeat in one object | caller, and a mistake throws | library |
| No repeat in a second object, after a restart, or by another holder of the key | caller, and nothing reports a mistake | library, by chance alone |
| The nonce reaches `decrypt` | caller, and a mistake throws | library |
| At most 2^32 messages under one key with random 12-byte nonces | caller, and nothing reports a mistake | caller, and nothing reports a mistake |

The second design leaves less to the caller. It cannot follow a protocol that fixes the nonce. Both are needed, and the API has the first.

### Two byte arrays in the wrong order

Kotlin and Java accept byte arrays in any order. Swift requires the argument labels.

| Function | Swapped arguments | Result |
|---|---|---|
| `hmacSha256` | `key`, `message` | a wrong tag, for every size |
| `hkdfSha256`, `hkdfSha256Extract` | any two of the arrays, unless `salt` is null | wrong bytes, for every size |
| `hkdfSha256Expand` | `prk`, `info` | throws when `info` has fewer than 32 bytes, otherwise wrong bytes |
| `encrypt` | `nonce` and another array | throws, unless the other array has the size of a nonce |
| `encrypt` | `plaintext`, `associatedData` | a result that `decrypt` refuses |
| `decrypt` | any two | throws |
| `signDigest` | `digest`, `extraEntropy` | a signature that `verifyDigest` refuses |
| `sign`, `signSchnorr` | `message` and the 32 random bytes | throws, unless the message has 32 bytes, and `verify` then refuses the signature |
| `XOnlyPublicKey.verify` | `signature`, `message` | false |

The worst single case is `encrypt` with a plaintext of the size of a nonce. The plaintext then becomes the nonce, which the caller sends in the clear. An `Aes256Gcm` for several nonce sizes accepts more such plaintexts.

The functions of `hashes` report the least. A swap in `hmacSha256` also weakens the tag. HMAC pads a short key with zeros [4], so when the message takes the place of the key, a message of fewer than 64 bytes and the same message with a zero byte added get the same tag. If both sides make the same mistake, no test between them fails.

`HmacSha256(key).update(message).digest()` takes one array in each call and leaves no pair to swap.

Java callers have one more silent mistake. The last argument of `MessageDigest.update` is a length, and that of `Sha256.update` is an index. `update(data, 16, 32)` hashes 16 bytes here and 32 bytes there. The KDoc says so, and the Kotlin convention of `startIndex` and `endIndex` is worth keeping.

### Where the axiom gives no answer

- Whether an error should be an exception or a Boolean.
- Whether `extraEntropy` of `sign` and `auxRand` of `signSchnorr` should share a name. Each follows its standard.
- Whether `sharedSecret` should return the raw x-coordinate. That leaves a step to the caller, but a protocol with its own key derivation needs it.
- How to weigh one mistake against another. The counts treat a repeated nonce and a wrong size as equal, and they are not.

## Findings

The order is by importance. The sections above already accept the coupled hash object and the redundant functions of `hashes`.

| | Finding | Verdict |
|---|---|---|
| F1 | No function encrypts without a nonce from the caller | add a class |
| F2 | Swift has no defaults, also for the arguments that carry a security rule | change before the first release (done) |
| F3 | No function checks an HMAC tag | add a function |
| F4 | Swapped arrays give no error in `hashes` | KDoc |
| F5 | `Aead` does not tell its nonce size | add a property |
| F6 | `curves` hides the modules that its KDoc sends callers to | change the dependency (done) |
| F7 | The recovery id is part of a signature but not of its bytes | KDoc |
| F8 | Recovery does not mention the low-s rule | KDoc (done) |
| F9 | Keys in objects cannot be cleared | accept, KDoc |
| F10 | `Sha256.BLOCK_SIZE` serves no caller | change before the first release (done) |
| F11 | A `PublicKey` gives no `XOnlyPublicKey` | add when a caller needs it |

### F1. No function encrypts without a nonce from the caller

This FR has no DP: encrypt a message when no protocol fixes the nonce. The caller has to do the work in the nonce table above. A class can add it without a change to `Aead`:

```kotlin
public class ManagedNonce(cipher: Aead) {
    @JvmOverloads
    @Throws(IllegalStateException::class)
    public fun encrypt(plaintext: ByteArray, associatedData: ByteArray = ByteArray(0)): ByteArray

    @JvmOverloads
    @Throws(InvalidCiphertextException::class)
    public fun decrypt(ciphertext: ByteArray, associatedData: ByteArray = ByteArray(0)): ByteArray
}
```

The result is the nonce, the encrypted bytes and the tag. The cost is one public class, a second layout of a ciphertext, and F5. It breaks no caller, so it can come after the first release.

### F2. Swift has no defaults

The Objective-C framework of Kotlin/Native exports a function with default arguments once, with all its parameters. `@JvmOverloads` helps Java only. A Swift caller therefore writes `signSchnorr(message:auxRand:)`, `verify(signature:message:requireLowS:)`, `encrypt(plaintext:nonce:associatedData:)` and `update(data:startIndex:endIndex:)`.

Most of these defaults are harmless values, such as an empty array or null. Three kinds are not:

- `auxRand`: Kotlin and Java get fresh random bytes, which BIP-340 recommends against side-channel attacks. A Swift caller can pass 32 zeros. BIP-340 allows that, and the caller loses the protection [6].
- `requireLowS`: Kotlin and Java get the rule of the curve. A Swift caller has to know it.
- `endIndex`: a value that is too small hashes a part of the array, and nothing reports it.

Overloads give Swift the short form:

```kotlin
@Throws(IllegalStateException::class)
public fun signSchnorr(message: ByteArray): ByteArray

@Throws(IllegalArgumentException::class)
public fun signSchnorr(message: ByteArray, auxRand: ByteArray): ByteArray
```

The same split applies to `verify`, `verifyDigest`, and `update` of both hash classes. `update(data, startIndex, endIndex)` can keep the default of `endIndex`. Java sees the same methods as now. The cost is five more declarations. After a release, the change would remove the methods that compiled Kotlin code calls for the defaults.

### F3. No function checks an HMAC tag

FR2.2 asks for making and checking a tag, and `hashes` has only the first half. The caller must know `equalBytes`, and must not use `contentEquals` or `Arrays.equals`. The build script of `hashes` gives this as its reason for exposing `core`.

```kotlin
@Throws(IllegalStateException::class)
public fun verify(tag: ByteArray): Boolean // in HmacSha256
```

It ends the message as `digest` does, and compares with `equalBytes`. A tag of another length gives false. The cost is one function. It breaks no caller.

### F4. Swapped arrays give no error in `hashes`

A type for each role, such as a key type, would stop the swap in Kotlin. Every caller would then wrap its arrays, and the API would move away from noble (C5). For now, the KDoc of `hmacSha256`, `hkdfSha256` and `hkdfSha256Extract` should say that a swap gives no error, and the examples should name the arguments. If the ciphers ever get typed arguments, `hashes` should get them too: `encrypt` at least refuses a nonce of the wrong size, and `hmacSha256` refuses nothing.

`hkdfSha256Expand` has a related gap. An ECDH result has 32 bytes, so it passes as `prk`. RFC 5869 says that the extract step should not be skipped for a Diffie-Hellman value [5]. The KDoc of `prk` should say so.

### F5. `Aead` does not tell its nonce size

Code that takes an `Aead` works with all three ciphers, but it cannot make a nonce. `NONCE_SIZE` is a constant of each class, and the sizes differ: 24, 12 and 12 bytes. An `Aes256Gcm` can now also take a range of sizes, and nothing public tells that range.

```kotlin
public val nonceSizes: IntRange // in Aead
```

Every object accepts a nonce of `nonceSizes.first` bytes. `Aead` already has this property, and it is private. The cost is to make it public. Only Eukleis can extend `Aead`, so the property breaks no caller at any time. The review first proposed a single `nonceSize`, which no longer fits `Aes256Gcm`.

### F6. `curves` hides the modules that its KDoc sends callers to

The KDoc of `WeierstrassPrivateKey` tells callers to use `equalBytes` of `core` and `hkdfSha256` of `hashes`. `curves` has both modules as `implementation` dependencies. An application that depends on `curves` alone cannot call either function on the JVM until it adds the modules itself. `ciphers` and `hashes` expose `core` for this reason.

The change is `api(project(":hashes"))` in `curves`, which brings `core` with it. The cost is that a breaking change in `hashes` also becomes one for users of `curves`.

### F7. The recovery id is part of a signature but not of its bytes

`Signature` holds r and s for verification, and an optional recovery id for recovery. `equals` compares all three, and `toCompact` writes two. So `fromCompact(signature.toCompact())` is not equal to a `signature` that came from `sign`. A call of `recoverPublicKey` on the copy throws.

A second type for signatures with a recovery id would separate the two roles. It would add a class for each curve and a second way to sign. That costs more than it gives. The KDoc of `toCompact` and `toDer` should say what a round trip loses.

### F8. Recovery does not mention the low-s rule

`verify` refuses a high s by default. The KDoc of `recoverPublicKey` does not say what happens to one. If recovery accepts it, a protocol that recovers the signer instead of verifying accepts both forms of a signature. The KDoc should say so, and point to `isLowS` for protocols that allow one form.

### F9. Keys in objects cannot be cleared

`digest` overwrites the state of a hash object. A `PrivateKey` and an `Aead` keep their key until the runtime frees the memory. A `close()` function would clear it, but every other function of the class would then depend on whether `close()` ran. That is a new coupling, and several threads can use one `Aead`. Accept this, and say in the KDoc of both classes that the key stays in memory.

### F10. `Sha256.BLOCK_SIZE` serves no caller

`HmacSha256` uses the constant inside the module. A caller has `HmacSha256` and does not need it. Make it `internal`. A later release can make it public without breaking a caller. The other direction breaks callers.

### F11. A `PublicKey` gives no `XOnlyPublicKey`

`PrivateKey` has `xOnlyPublicKey`. The holder of a 33-byte public key has to drop its first byte, as BIP-340 describes [6], and call `XOnlyPublicKey.fromBytes`. The property `xOnlyPublicKey` on `Secp256k1.PublicKey` would do it. It can come later, because it breaks no caller.

## The owner's decisions

| Decision | What the analysis says |
|---|---|
| Common Kotlin, no secrets in branches or lookups, `@Throws` | They are constraints. No matrix conflicts with them. |
| API modelled on noble | No conflict. noble has a counterpart of F1. |
| Hash names without a hash argument | Speaks for it. A caller has one choice less to get wrong. |
| Shared Weierstrass base classes | They meet C8 and no FR of a caller today. Coupling can start with the second curve, because the base class declares one default for `requireLowS`, the rule of secp256k1. The source notes this. Accept. |
| Required nonce | **Speaks against it as the only way to encrypt** (F1). It speaks for keeping it for protocols that fix the nonce. |
| An object remembers its nonces | Accept. It catches a repeat in one object. It does not catch one in a second object, after a restart or by another holder of the key. The memory grows with each message, as the KDoc says: 2^32 nonces of 12 bytes take at least 48 GiB. |
| `core` exposed by `ciphers` and `hashes` | No conflict. It is needed because the caller joins the parts. `curves` lacks the same (F6). |

## Where the method fits badly

- **The FRs came after the API.** Suh warns that FRs taken from an existing design describe that design again [1]. A matrix here can show a coupling, but it cannot show that these are the right FRs.
- **The class depends on how the review draws the rows.** With `requireLowS` counted as a part of `verify`, one X disappears. The findings rest on the declarations, not on the labels.
- **An API has no tolerances.** Suh's DPs are values that a designer adjusts, and the matrix says in which order. A function signature is fixed once, so the order here is an order of decisions or calls.
- **Standards decide much of the structure.** HMAC depends on SHA-256 in every correct library.
- **The matrix does not show the inside.** Constant running time, speed and correct arithmetic need tests and measurements. Do and Suh also note that independent modules can still couple the functions of the software [3]. Here the module graph does not show which steps fall to the caller.

## How this was checked

The review compiled the four modules from a copy into a macOS framework with Kotlin/Native 2.5.0. It read the exported header and type-checked Swift calls against it. Calls of `signSchnorr`, `verify` and `update` without the arguments named in F2 fail today and pass with the overloads. The signatures in F1, F2, F3, F5 and F10 compile for the JVM in another copy. The compiled classes show that F2 leaves Java the same methods, with fewer declared exceptions. For F6, a module that depends on `curves` alone called `equalBytes` and `hkdfSha256`. It fails to compile for the JVM now, and compiles with the proposed dependency. The equal tags after a swap were computed with the `hmac` module of Python. The statements about functions without code rest on the KDoc.

## Sources

The review did not open Suh's books "The Principles of Design" (1990) and "Axiomatic Design: Advances and Applications" (2001). Its definitions come from [1].

1. Nam P. Suh, ["Introduction to Axiomatic Design"](https://web.mit.edu/2.882/www/chapter1/chapter1.htm), draft of chapter 1 of the book after "The Principles of Design", 3 December 1996. Definitions, both axioms, zigzagging and the theorems.
2. N. P. Suh and S. H. Do, ["Axiomatic Design of Software Systems"](https://www.axiomaticdesign.com/wp-content/uploads/cirp_ad_of_software.pdf), CIRP Annals, vol. 49, 2000.
3. S.-H. Do and N. P. Suh, ["Object-Oriented Software Design with Axiomatic Design"](https://www.axiomaticdesign.com/wp-content/uploads/icad2000_027.pdf), ICAD 2000. Read in part.
4. [RFC 2104](https://www.rfc-editor.org/rfc/rfc2104.txt), HMAC.
5. [RFC 5869](https://www.rfc-editor.org/rfc/rfc5869.txt), HKDF.
6. [BIP-340](https://github.com/bitcoin/bips/blob/master/bip-0340.mediawiki), Schnorr signatures for secp256k1.
7. [noble-ciphers](https://github.com/paulmillr/noble-ciphers), README and `src/utils.ts`.
