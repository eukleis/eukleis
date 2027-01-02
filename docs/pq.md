# `pq`

This page covers ML-KEM, the key encapsulation of FIPS 203. Two parties use it to get a shared secret over a connection that others can read. A large quantum computer could compute the shared secrets of ECDH and X25519 from what the parties sent, also years later from a recording. No such attack is known for ML-KEM.

## Agreeing on a secret

Only one of the two parties needs a key pair. The other one makes the secret and a ciphertext that carries it:

```kotlin
import dev.eukleis.pq.MlKem768

// Alice sends the bytes of her public key.
val privateKey = MlKem768.PrivateKey.generate()
val sent = privateKey.publicKey.toBytes()                   // 1184 bytes

// Bob sends the ciphertext back, and keeps the secret.
val encapsulation = MlKem768.PublicKey.fromBytes(sent).encapsulate()
val secretOfBob = encapsulation.sharedSecret                // 32 bytes
val ciphertext = encapsulation.ciphertext                   // 1088 bytes

// Alice gets the same secret from the ciphertext.
val secretOfAlice = privateKey.decapsulate(ciphertext)
```

**The secret can serve as a key.** All its 32 bytes are random, unlike those of a shared secret from ECDH. When you need more than one key, such as one for each direction, derive them with `hkdfSha256` of `hashes`.

**Each call of `encapsulate` makes a new secret.** So a new session gets new keys, also with an old key pair. But when someone learns the private key, they can read all recorded sessions of that key pair. Generate a key pair for each session to avoid this.

**A ciphertext does not tell who made it.** Anyone with the public key can make one. And someone who can replace the public key on its way can agree on one secret with each party. So check that the public key belongs to the other party, for example with a signature or a certificate.

## A wrong ciphertext gives no exception

`decapsulate` throws an `IllegalArgumentException` when the ciphertext has the wrong number of bytes. In every other case it returns 32 bytes. When someone has changed the ciphertext, or made it for another key, these bytes are a hash that nobody else can compute, and the same in each call. No function tells you about it, because FIPS 203 does not permit that.

So the two parties can have different secrets and not know it. They find out with the first encrypted message, because `decrypt` of [`ciphers`](ciphers.md) refuses a message under another key. A protocol where nobody sends such a message needs a check of its own, such as an HMAC that each party computes with a key from the secret.

## The three parameter sets

| | Public key | Ciphertext | Security category of NIST |
|---|---|---|---|
| `MlKem512` | 800 bytes | 768 bytes | 1, at least as hard to break as AES-128 |
| `MlKem768` | 1184 bytes | 1088 bytes | 3, at least as hard to break as AES-192 |
| `MlKem1024` | 1568 bytes | 1568 bytes | 5, at least as hard to break as AES-256 |

**Use `MlKem768` unless a protocol says otherwise.** NIST recommends it as the default, in section 8 of FIPS 203. The three have the same functions. Public keys and ciphertexts of another set have another size, so the functions refuse them.

## Keys

**A private key is its seed of 64 bytes.** `toSeed` returns it and `fromSeed` reads it. Any 64 bytes are a seed. They are the values d and z of FIPS 203, in this order. **Store the name of the parameter set next to the seed.** `MlKem512.PrivateKey.fromSeed` accepts a seed that you stored for `MlKem768`, and makes another key from it.

Some libraries store the expanded key of FIPS 203 instead, which has 1632, 2400 or 3168 bytes. Eukleis does not read it, and nobody can compute the seed from it. RFC 9935, which defines the keys in certificates and PEM files, recommends the seed. Eukleis reads no ASN.1, so take the seed out of such a file first.

`PublicKey.fromBytes` makes the two checks of FIPS 203. It throws an `IllegalArgumentException` for a wrong number of bytes, and for a key with a number of 3329 or more.

`toString()` of a private key names the parameter set and holds no part of the key. Two objects with the same private key are not equal. To compare private keys, pass their seeds to `equalBytes` of `core`. Two public keys are equal when they have the same bytes.

**Keep the object when you use a key more than once.** The first call of `encapsulate` computes a matrix from the public key, and later calls take it from the object. On a private key, the first use of `publicKey` or `decapsulate` computes the numbers of the key from the seed, and the object keeps those too. A public key object holds about 4, 7 or 12 KiB for the three parameter sets, and a private key object 1, 1.5 or 2 KiB more.

## Together with X25519

ML-KEM is much younger than ECDH, and someone could still find an attack on it that needs no quantum computer. So many protocols use it together with X25519, and the secret stays safe when one of the two is broken. TLS 1.3 has X25519MLKEM768 for this, in [RFC 10024](https://www.rfc-editor.org/rfc/rfc10024).

Eukleis has no function for such a combination. If you need one, follow a published construction, such as [X-Wing](https://datatracker.ietf.org/doc/draft-connolly-cfrg-xwing-kem/). ML-KEM resists an attacker who sends changed ciphertexts and sees what happens with the secrets. FIPS 203 warns that a combination might not. [SP 800-227](https://csrc.nist.gov/pubs/sp/800/227/final) has more on this.

## Speed

`MlKem768` on an Apple M5 Pro, with JDK 21 and Node 24:

| | JVM | macOS | Wasm | JS |
|---|---|---|---|---|
| New key pair | 18 µs | 19 µs | 31 µs | 43 µs |
| `encapsulate`, new object | 21 µs | 23 µs | 37 µs | 53 µs |
| `encapsulate`, same object again | 11 µs | 13 µs | 24 µs | 24 µs |
| `decapsulate`, new object | 38 µs | 40 µs | 65 µs | 83 µs |
| `decapsulate`, same object again | 18 µs | 20 µs | 33 µs | 35 µs |

The times with a new object include `fromBytes` or `fromSeed`. `MlKem512` takes 0.6 to 0.8 times as long, and `MlKem1024` 1.3 to 1.6 times. The speed on Linux, iOS and Android is not measured yet. [Benchmarks](building.md#benchmarks) says how to measure it.

On Wasm, the times also depend on the rest of the application, because that changes which calls the optimizer and V8 inline. The table has the times of the `benchmarks` module. In a program with `MlKem768` alone, `decapsulate` with a new object took 60 µs.

A compiler option of the application brings `encapsulate` with a new object from 37 µs to 27 µs, and `decapsulate` from 65 µs to 47 µs. [Speed on Wasm](curves.md#speed-on-wasm) describes it and what it costs.

## Side channels

In the source code, no branch and no memory address depends on the private key, on the shared secret, or on whether a ciphertext was right. CI [checks the machine code](building.md#secrets-in-the-machine-code) for Linux on x64 and arm64 after each change. The machine code of the other targets was not checked for ML-KEM, and on JS, times can depend on secrets. [SECURITY.md](../SECURITY.md#timing) says why. The functions overwrite their copies of secrets.
