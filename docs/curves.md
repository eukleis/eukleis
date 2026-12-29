# `curves`

This page covers the keys and ECDH of secp256k1 and P-256. ECDSA and the Schnorr signatures of BIP-340 are declared and have no code yet: each of their functions throws a `NotImplementedError`.

`Secp256k1` and `P256` have the same functions for keys and ECDH. A key of one curve does not compile in a call for the other.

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

## Side channels

For a valid private key, no branch and no memory address depends on the key. The source code was checked for this. For the multiplication of points, so was the machine code for macOS and Linux. Nobody has checked the machine code that a JVM or a JavaScript engine makes while the program runs.
