# `curves`

This page covers the keys, ECDSA and ECDH of secp256k1 and P-256, the Schnorr signatures of BIP-340, which exist for secp256k1 only, the key exchange [X25519](#x25519), and the signatures [Ed25519](#ed25519).

`Secp256k1` and `P256` have the same functions for keys, ECDSA and ECDH. A key or a signature of one curve does not compile in a call for the other. `X25519` and `Ed25519` each have keys of their own kind, and the sections up to [ECDH](#ecdh) are not about them.

## Keys

```kotlin
import dev.eukleis.curves.P256

val privateKey = P256.PrivateKey.generate()
val stored = privateKey.toBytes()                     // 32 bytes
val restored = P256.PrivateKey.fromBytes(stored)

val publicKey = privateKey.publicKey
val sent = publicKey.toBytes()                        // 33 bytes, compressed
val long = publicKey.toBytes(compressed = false)      // 65 bytes, uncompressed
check(P256.PublicKey.fromBytes(sent) == publicKey)
```

Java code makes the keys with static methods, such as `P256.PrivateKey.generate()`.

`PrivateKey.fromBytes` takes 32 bytes, with the highest first, of a number from 1 to n-1, where n is the order of the curve. `PublicKey.fromBytes` takes the two forms of SEC 1:

| Form | Bytes |
|---|---|
| compressed | 02 for an even y or 03 for an odd one, then x: 33 bytes |
| uncompressed | 04, then x, then y: 65 bytes |

Both functions throw an `IllegalArgumentException` for anything else. `PublicKey.fromBytes` refuses a point that is not on the curve, a coordinate of p or more, and the point at infinity. It also refuses every other first byte, such as 06 and 07 of the hybrid forms, and 05 of the compact form that some libraries read. It reads no ASN.1, so take the key out of a certificate or a PEM file first.

`toString()` of a private key names the curve and holds no part of the key. Two objects with the same private key are not equal. To compare private keys, pass their bytes to `equalBytes` of `core`.

## ECDSA

```kotlin
import dev.eukleis.curves.Secp256k1

val privateKey = Secp256k1.PrivateKey.generate()
val signature = privateKey.sign(message)
val sent = signature.toCompact()                      // 64 bytes

// The other party has the message, the 64 bytes and the public key.
val received = Secp256k1.Signature.fromCompact(sent)
val isValid = privateKey.publicKey.verify(received, message)
```

`sign` and `verify` hash the message with SHA-256. For a protocol with another hash, compute the 32 bytes yourself and call `signDigest` and `verifyDigest`. A digest that arrived together with the signature proves nothing, so compute it from the message.

`sign` takes its nonce from the key and the message, as RFC 6979 describes. It needs no random source, and one message always gives the same signature. The second argument is 32 bytes that go into the computation of the nonce. With random ones, from `randomBytes`, two signatures of one message differ. That adds protection against an attacker who disturbs the computation or measures it many times.

### Two valid signatures for one message

For every valid signature (r, s), the pair (r, n - s) is valid too, and anyone can compute it. So do not use the bytes of a signature as an id of a message or a transaction. A protocol can allow only the one whose s is at most half of n, the low s:

| | `sign` | `verify(signature, message)` |
|---|---|---|
| `Secp256k1` | always makes a low s | refuses a high s |
| `P256` | leaves s as it is, high for about every second signature | accepts both |

`verify(signature, message, requireLowS)` sets the rule for one call, and `signature.isLowS` tells which of the two a signature is.

The rule stops other people from changing a signature. It does not stop the holder of the private key, who can sign the same message again with another nonce and get another signature with a low s. So a signature with a low s is no id either.

### Bytes of a signature

| Form | Bytes | Functions | Used by |
|---|---|---|---|
| compact | r and then s: 64 bytes | `toCompact`, `fromCompact` | JSON Web Tokens |
| DER | an ASN.1 sequence of r and s: at most 72 bytes | `toDer`, `fromDer` | TLS, passkeys, Bitcoin transactions |

`fromCompact` and `fromDer` throw an `IllegalArgumentException` when r or s is 0, or n or more. `fromDer` also refuses every encoding that is not DER, such as a length in a longer form than needed or bytes after the sequence. `verify` gets an object of `Signature`, so a signature that cannot be read never reaches it. Catch the exception where you would return false.

### The public key from a signature

`signature.recoverPublicKey(message)` computes the public key of the signer. It needs the recovery id, a number from 0 to 3. A signature from `sign` has one in `recoveryId`. No form of the bytes holds it, so send it next to them, and pass it back as the second argument:

```kotlin
val recoveryId = signature.recoveryId
val publicKey = Secp256k1.Signature.fromCompact(sent, recoveryId).recoverPublicKey(message)
check(publicKey == privateKey.publicKey)
```

**A key that comes back proves nothing by itself.** Random numbers as r and s give some key about every second time, for any message. Compare it with the key or the address that you expect. For `recoverPublicKeyFromDigest`, compute the digest from the message yourself: anyone can make a digest and a signature that give the key they want. Recovery accepts a high s on both curves, so check `isLowS` too when the protocol allows only a low s.

Ethereum adds 27 or another number to the recovery id, so subtract it first. Then refuse everything except 0 and 1, as Ethereum does. `fromCompact` also takes 2 and 3, which stand for an x-coordinate of n or more, and recovery can give a key for them.

## Schnorr signatures

BIP-340 defines them for secp256k1. Bitcoin uses them in Taproot, and Nostr uses them for its events.

```kotlin
import dev.eukleis.curves.Secp256k1

val privateKey = Secp256k1.PrivateKey.generate()
val sentKey = privateKey.xOnlyPublicKey.toBytes()     // 32 bytes
val signature = privateKey.signSchnorr(message)       // 64 bytes

// The other party has the message, the 32 bytes and the 64 bytes.
val publicKey = Secp256k1.XOnlyPublicKey.fromBytes(sentKey)
val isValid = publicKey.verify(signature, message)
```

**The public key is only the x-coordinate.** It stands for the point with that x and an even y. The compressed form of a `PublicKey` has the same 32 bytes after its first byte. `XOnlyPublicKey.fromBytes` throws an `IllegalArgumentException` when no point has this x. The private keys d and n - d have the same x-only public key.

**The message can have any length.** `signSchnorr` and `verify` hash it as BIP-340 says. A protocol that signs a digest passes its 32 bytes as the message. This is what Bitcoin and Nostr do. A digest that arrived together with the signature proves nothing about the content, so compute it from the content before you call `verify`.

**Use one key for one kind of message.** Otherwise a signature that was made for one purpose can be valid for another. When one key has to sign several kinds of messages, BIP-340 recommends one of two methods. Either sign a tagged hash of the message, whose tag names the purpose, or put 33 bytes that name the purpose in front of the message.

**Two signatures of one message differ**, because `signSchnorr` mixes 32 new random bytes into the nonce. Pass your own 32 bytes as the second argument to get the same signature each time, for example to compare with a test vector.

`signSchnorr` verifies the new signature before it returns it, and throws an `IllegalStateException` when it is not valid. An attacker who disturbs the computation could otherwise compute the private key from the wrong signature. This check takes most of the time of a signature.

`verify` returns false for every signature that is not valid, also for one that does not have 64 bytes. A valid signature cannot be changed into another valid one without the private key. The holder of the private key can make many signatures of one message, so a signature is no id of a message.

## ECDH

Two parties that know each other's public key compute the same 32 bytes:

```kotlin
import dev.eukleis.curves.P256
import dev.eukleis.hashes.hkdfSha256

// Alice has privateKey, and received the bytes of Bob's public key.
val bobPublicKey = P256.PublicKey.fromBytes(received)
val shared = privateKey.sharedSecret(bobPublicKey)

val info = "my protocol encryption".encodeToByteArray() + privateKey.publicKey.toBytes() + bobPublicKey.toBytes()
val encryptionKey = hkdfSha256(shared, null, info, 32)
```

**Do not use the shared secret as a key.** It is the x-coordinate of a point, and only about half of all 32-byte values are one. `hkdfSha256` makes keys from it. The third argument names the use of the key. With both public keys in it, in an order that both parties know, the key belongs to these two key pairs only.

**The same two key pairs always give the same key.** A cipher such as AES-GCM breaks when a nonce comes twice with one key, so a second session with that key must not start its nonces again. For a new key in each session, both parties have to add something new. Each one generates a new key pair for the session. Or each one sends 32 new random bytes, and both pass the two values, in an order that both know, as the salt, which is the second argument. When only one party adds something new, an attacker can send its old message again, and the other party then uses the old key again.

ECDH does not tell who the other party is. Someone who can replace the public keys on their way can agree on one secret with each party. So check that the public key belongs to the other party, for example with a signature or a certificate.

## X25519

X25519 is the key exchange of RFC 7748 on Curve25519. Its keys serve only this purpose, so they have no `sign` and no `verify`.

```kotlin
import dev.eukleis.curves.X25519
import dev.eukleis.hashes.hkdfSha256

// Alice sends the 32 bytes of her public key, and received the 32 bytes of Bob's.
val privateKey = X25519.PrivateKey.generate()
val sent = privateKey.publicKey.toBytes()
val bobPublicKey = X25519.PublicKey.fromBytes(received)
val shared = privateKey.sharedSecret(bobPublicKey)

// Bob puts the public key of Alice first too.
val info = "my protocol encryption".encodeToByteArray() + sent + bobPublicKey.toBytes()
val encryptionKey = hkdfSha256(shared, null, info, 32)
```

The rules of [ECDH](#ecdh) hold here too. The shared secret is not a key, so derive keys from it. The same two key pairs always give the same one. And it does not tell who the other party is.

Keys and shared secrets have their lowest byte first, as RFC 7748 says. The numbers of the other two curves start with the highest.

**Any 32 bytes are a private key.** X25519 ignores four of the bits and takes a fifth for 1, as the RFC says. `toBytes` still returns the bytes that the key was made from.

**`PublicKey.fromBytes` refuses points of low order**, with an `IllegalArgumentException`. With such a key, the shared secret is 0 for every private key, so an attacker who sends one knows the secret. The RFC leaves the check to the protocol, which compares the shared secret with 0. Here you do not need to, because no `PublicKey` holds such a point.

**All other 32 bytes are a public key.** The function ignores the highest bit, and a number of p = 2^255 - 19 or more stands for its remainder mod p. So each public key has at least two encodings. `==` compares the numbers. `toBytes` returns the bytes that arrived, so that both parties hash the same bytes.

**Do not use a public key as the name of its owner.** Anyone can change the highest bit of a key, and `toBytes` then returns other bytes for an equal key. For each key, anyone can also compute others that are not equal to it and give the same shared secrets. RFC 7748 warns of them in section 7. With both public keys in the input of `hkdfSha256`, as in the example, such a key leads to another `encryptionKey`.

The first use of `publicKey` computes the key, and later uses return the stored key. It takes the table of points of Ed25519, so the first key of a program takes [longer](#speed). These are the times on an Apple M5 Pro, with JDK 21 and Node.js 24, and on Wasm with the checks of [the index](#speed-on-wasm):

| | First `publicKey` | `sharedSecret` |
|---|---|---|
| JVM | 20 µs | 50 µs |
| macOS | 25 µs | 51 µs |
| Wasm | 31 µs | 67 µs |
| JS | 0.75 ms | 2.5 ms |

## Ed25519

Ed25519 is the signature scheme of RFC 8032 on the curve edwards25519. Its keys serve only this purpose, so they have no `sharedSecret`.

```kotlin
import dev.eukleis.curves.Ed25519

val privateKey = Ed25519.PrivateKey.generate()
val sentKey = privateKey.publicKey.toBytes()          // 32 bytes
val signature = privateKey.sign(message)              // 64 bytes

// The other party has the message, the 32 bytes and the 64 bytes.
val publicKey = Ed25519.PublicKey.fromBytes(sentKey)
val isValid = publicKey.verify(signature, message)
```

**Any 32 bytes are a private key.** RFC 8032 calls them the private key, and many libraries call them the seed. Some libraries write 64 bytes, which are the private key and then the public key. `PrivateKey.fromBytes` refuses these, so pass only the first 32 of them.

**The message can have any length.** `sign` and `verify` hash it with SHA-512, as part of the scheme. Ed25519ctx and Ed25519ph of the same RFC give other signatures, and Eukleis does not have them.

**One message always gives the same signature.** The nonce comes from the private key and the message, so `sign` needs no random source. It does not check the new signature. Someone who causes an error in the computation, for example with a laser, can learn enough from a wrong signature and a right one of the same message to sign with the key. [SECURITY.md](../SECURITY.md#physical-access) has more on this.

**Nobody can change a valid signature into another one for the same message** without the private key. The holder of the private key can make many, so a signature is no id of a message. For a public key of small order, anyone can make signatures that `verify` accepts, as the next section says.

### Two rules for verifying

RFC 8032 leaves open whether some unusual signatures are valid. [Libraries disagree about them](https://eprint.iacr.org/2020/1244). Nobody gets one by signing as the RFC says. Someone has to make it on purpose. So there are two functions:

| | `verify` | `verifyStrict` |
|---|---|---|
| Rules | [ZIP 215](https://zips.z.cash/zip-0215) | those of ZIP 215, and the two rows below |
| The public key has a small order | can return true | returns false |
| The public key, or the point in the signature, is not in the one encoding that the RFC allows | can return true | returns false |

- **Use `verify` when all parties have to agree on which signatures are valid**, as the nodes of a blockchain do. ZIP 215 settles each case, so all programs that follow it give the same answer. Zcash uses these rules, and noble does by default.
- **Use `verifyStrict` when a signature has to prove that its signer chose this message, and the signer chose the public key.** Eight points have a small order, and they have 14 encodings in all. For such a public key, anyone can make a signature that `verify` accepts for every message. `PublicKey.fromBytes` accepts all 14.

Both functions return false for every signature that is not valid, also for one that does not have 64 bytes. Both refuse a signature whose second half is a number of n or more, where n is the order of the base point.

### Public keys

`PublicKey.fromBytes` takes 32 bytes: the y-coordinate, with the lowest byte first, and one bit of x as the highest bit. It throws an `IllegalArgumentException` when the curve has no point with this y. About half of all values have none. It accepts the encodings that ZIP 215 accepts and RFC 8032 refuses: a y of p = 2^255 - 19 or more, and a 1 as the bit of x when x is 0.

`toBytes` returns the bytes that arrived, and `==` compares them. The signature depends on these bytes, so two encodings of one point are two keys.

### Speed

These are the times for a message of 32 bytes on an Apple M5 Pro, with JDK 21 and Node.js 24, and on Wasm with the checks of [the index](#speed-on-wasm):

| | `sign` | `verify` |
|---|---|---|
| JVM | 21 µs | 68 µs |
| macOS | 27 µs | 76 µs |
| Wasm | 36 µs | 108 µs |
| JS | 0.84 ms | 3.3 ms |

The first use of `publicKey` computes the key, which takes 10 to 30 % longer than `sign`. The first `sign` of a private key needs it too. Later uses take the stored key. `PublicKey.fromBytes` is not in the times of `verify`. It adds 6 to 11 %.

The first `publicKey`, `sign` or `verify` of a program also computes a table of points, once. In a new process, that call takes about 0.4 ms on macOS, 4 ms on Wasm, 18 ms on the JVM and 25 ms on JS. Except on macOS, much of this is the time to load and compile the code.

## Side channels

For a valid private key, no branch and no memory address depends on the key, or on the nonce of a signature. One thing about a nonce shows: whether ECDSA had to go on to the next one, which happens about once in 2^32 signatures on P-256. The refused nonce is not used. The source code was checked for this. For the multiplication of points, so was the machine code for macOS and Linux. For X25519 and for signing with ECDSA, Schnorr and Ed25519, so was the machine code for macOS. CI [checks the machine code](building.md#secrets-in-the-machine-code) for Linux on x64 and arm64 after each change, for signing, public keys and shared secrets. On JS, times are known to depend on the key. [SECURITY.md](../SECURITY.md#timing) says why, and what was checked for the JVM and Wasm.

## Speed on Wasm

On Wasm, the Kotlin compiler adds a check of the index to almost every array access. The check is a function call, and V8, the engine of Node.js and Chrome, often does not inline it. An application can leave the checks out in its build script:

```kotlin
kotlin {
    wasmJs {
        compilerOptions {
            freeCompilerArgs.add("-Xwasm-enable-array-range-checks=false")
        }
    }
}
```

The option counts when the application is linked, so Eukleis cannot set it. These are the times with Kotlin 2.5.0 and Node 24 on an Apple M5 Pro:

| | With the checks | Without them |
|---|---|---|
| `Secp256k1`, `signDigest` | 62 µs | 48 µs |
| `Secp256k1`, `verifyDigest` | 148 µs | 103 µs |
| `Secp256k1`, `signSchnorr` | 208 µs | 145 µs |
| `P256`, `signDigest` | 66 µs | 53 µs |
| `P256`, `verifyDigest` | 205 µs | 153 µs |

**The option applies to all code of the application, also to other libraries.** Wasm checks each index itself, so an access out of range never reads other memory. But the call then ends with a `RuntimeError` of JavaScript. Kotlin code cannot catch it, and `finally` blocks do not run. So do not set the option when any code catches an `IndexOutOfBoundsException` of an array access.

The functions of Eukleis check the sizes and ranges of their arguments themselves. They throw the same exceptions with the option as without it, and all Wasm tests of the library pass both ways.
