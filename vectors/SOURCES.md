# Test vector sources

The files in this folder are copies of published test vectors. The build compiles them into the tests, see [Test vectors](../docs/test-vectors.md).

A file outside `rfc/` and `cctv/` has the same bytes as the published file. A file in those two folders holds values from a published text, because the publisher has no data file to copy.

`./gradlew check` compares every file here with its row in the tables below. It fails when a file is missing from the tables, when its SHA-256 differs, or when the build finds another number of test cases in it. Only a file named `LICENSE` has `-` in the last column. Every other file needs its number of test cases.

## Wycheproof

- Origin: <https://github.com/C2SP/wycheproof>, folder `testvectors_v1/`
- Commit: `cb2308fa39a7451e03405ef4796d62dc9924d82d` of 2026-12-14
- Licence: Apache-2.0. `wycheproof/LICENSE` is the copy from the same commit.

| File | SHA-256 | Test cases |
|---|---|---|
| `wycheproof/LICENSE` | `58d1e17ffe5109a7ae296caafcadfdbe6a7d176f0bc4ab01e12a689b0499d8bd` | - |
| `wycheproof/aes_gcm_test.json` | `985e5ecc172e181eaf49e89508b9470dcf478002eb7e8559c707eb42dc97dfe7` | 316 |
| `wycheproof/chacha20_poly1305_test.json` | `fe61d25f90e1bde4461d00eafe61049e5f29bd999f36b766df9cda90906ad53d` | 325 |
| `wycheproof/ecdh_secp256k1_test.json` | `049fa2be70e9db836a043aba6132b53cd97de4c0de5277bca6d65a2770075cae` | 752 |
| `wycheproof/ecdh_secp256r1_ecpoint_test.json` | `648f16d077caf2400d02331ca51f44744c72c799830c8d0595d0b18b6dd9f886` | 355 |
| `wycheproof/ecdsa_secp256k1_sha256_bitcoin_test.json` | `d3729ce83ff9740c45e74921009a4061eff6c09185b8dd1225ccd06ac57048a4` | 464 |
| `wycheproof/ecdsa_secp256k1_sha256_p1363_test.json` | `7a339efc7134fb2495cd32afdbd692e0f86427d3c24e9073f6a7d858bb8788d2` | 252 |
| `wycheproof/ecdsa_secp256k1_sha256_test.json` | `43db761c0a2eae71fb0755d355d5130e28ce64a5b07846cf27e7072082597a81` | 476 |
| `wycheproof/ecdsa_secp256r1_sha256_p1363_test.json` | `c60de693930e386c3a5472d08081623ef8504decc54b38ac01ec6b2a2575c986` | 262 |
| `wycheproof/ecdsa_secp256r1_sha256_test.json` | `182db4f3e230f6f9fa9f800d2a614dede30284b8e8438bbfe1171905402e9332` | 484 |
| `wycheproof/hkdf_sha256_test.json` | `bb2b462a38b251cb52a2aede706d6d4b62b26864f4e80c95497507ddb07c5f1e` | 86 |
| `wycheproof/hmac_sha256_test.json` | `2d201cfa61d1bf95e6f5d07d96634b4a348b31e8eaa277ad7c8d09677b7a743f` | 174 |
| `wycheproof/xchacha20_poly1305_test.json` | `a79de072571b90eb40c3a63ce0c7f75dcb4b62323c8870228e1f61dcc61d63a9` | 315 |

## NIST CAVP

- Origin: four archives of NIST's Cryptographic Algorithm Validation Program, the first two downloaded on 2026-12-28, the third on 2026-12-29 and the fourth on 2026-12-30:
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/shs/shabytetestvectors.zip>, SHA-256 `929ef80b7b3418aca026643f6f248815913b60e01741a44bba9e118067f4c9b8`, for the `SHA256` files
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/mac/gcmtestvectors.zip>, SHA-256 `f9fc479e134cde2980b3bb7cddbcb567b2cd96fd753835243ed067699f26a023`, for the `gcm` files
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/dss/186-4ecdsatestvectors.zip>, SHA-256 `fe47cc92b4cee418236125c9ffbcd9bb01c8c34e74a4ba195d954bcb72824752`, for `KeyPair.rsp`
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/aes/KAT_AES.zip>, SHA-256 `a203b16c9246b2ebae31dee5de21a606be80cf78ceabaca37150236fa098eb60`, for the `ECB` files
- Commit: none. NIST publishes the archives without version numbers. The first lines of each file give its CAVS version and the date NIST generated it.
- Licence: the files state none. NIST is an agency of the United States government, and 17 U.S.C. 105 gives works of that government no copyright protection in the United States.

`SHA256Monte.rsp` counts as 101 test cases: the seed, then the 100 checkpoints. `KeyPair.rsp` counts as 165: ten key pairs for each of 15 curves, and a line `N = 10` for each curve, which the build reads as a test case of its own.

| File | SHA-256 | Test cases |
|---|---|---|
| `nist-cavp/ECBGFSbox256.rsp` | `6b0800d4d666d57abaaa4ede64c9dbdbf5ab2239a13adcac5ce516516dedf526` | 10 |
| `nist-cavp/ECBKeySbox256.rsp` | `010a648bfc725f0ea2bd6e9892c88498cd71d805bac84c3f93199e1d919aba03` | 32 |
| `nist-cavp/ECBVarKey256.rsp` | `41026476e854b2e941804726300da7222c5f7ee5b28490a1e52c4ebfbb9dfc11` | 512 |
| `nist-cavp/ECBVarTxt256.rsp` | `0be3b50f6b3e28e34e16f72d1acbcea4e3c240d725a32b30917b9e560e8ef24e` | 256 |
| `nist-cavp/KeyPair.rsp` | `a85cc17bf78868326dffde6ebfc298987fe187606d406ba5dd417d491d67411d` | 165 |
| `nist-cavp/SHA256LongMsg.rsp` | `6fac36f37360bcf74ffcf4465c18e30d6d5a04cc90885b901fc3130c16060974` | 64 |
| `nist-cavp/SHA256Monte.rsp` | `29ea30c6bb4b84e425fb8c1d731c6bb852dac935825f2bd1143e5d3c4f10bfb9` | 101 |
| `nist-cavp/SHA256ShortMsg.rsp` | `75e1cb83994638481808e225b9eb0c1ebd0c232d952ac42b61abce6363be283c` | 65 |
| `nist-cavp/gcmDecrypt256.rsp` | `ed318735a517d5a85c82d2846c23dcf56e57a352fb0f0a163d9e7617a7bd12ad` | 7875 |
| `nist-cavp/gcmEncryptExtIV256.rsp` | `4448b4998c3f58cd9f5542ddf7c573189a721ff3d3ac24cd5177bb4910a787f8` | 7875 |

## BIP-340

- Origin: <https://github.com/bitcoin/bips>, file `bip-0340/test-vectors.csv`
- Commit: `200f9b26fe0a2f235a2af8b30c4be9f12f6bc9cb` of 2023-04-20, the last commit that changed the file. On 2026-12-28 the file at `master` was identical.
- Licence: BSD-2-Clause, as the header of BIP-340 states. Its authors are Pieter Wuille, Jonas Nick and Tim Ruffing.

| File | SHA-256 | Test cases |
|---|---|---|
| `bip-340/test-vectors.csv` | `34c9d1d9c3a88d524bc80778540dc43f8306ec249a7485293063c376db851c2d` | 19 |

## tiny-secp256k1

- Origin: <https://github.com/bitcoinjs/tiny-secp256k1>, file `tests/fixtures/ecdsa.json`
- Commit: `e1fd7a77bb0ca87fb4726fb1fd4f424f30a04db9` of 2026-10-26
- Licence: MIT. `tiny-secp256k1/LICENSE` is the copy from the same commit.

RFC 6979 has no test vectors for secp256k1. This file has deterministic signatures of 32-byte digests on that curve, with a low s and the recovery id. `d` is the private key, and `m` is the digest. noble-curves has a version of the file without the recovery ids.

The 2,062 test cases are 2,020 signatures in the list `valid`, 5 digests in `extraEntropy`, and 37 inputs in `invalid.sign`, `invalid.verify` and `invalid.recover` that a library has to refuse. A case of `extraEntropy` has six signatures of one digest, five of them with extra entropy. The file does not hold the extra entropy itself: `tests/ecdsa.js` of the same commit does.

| File | SHA-256 | Test cases |
|---|---|---|
| `tiny-secp256k1/LICENSE` | `ae6f2b755062444d218c8de466a0c73b686f89285855353a2eae0ade5933d661` | - |
| `tiny-secp256k1/ecdsa.json` | `b830aa30d0ab3b6c51440caffac9206b24ae5450a387a2db73789f5ce795595d` | 2062 |

## Community Cryptography Test Vectors

- Origin: <https://github.com/C2SP/CCTV>, file `RFC6979/README.md`
- Commit: `fd8cecee5f7746d0c6b8c3f4530c8976d629cbfa` of 2023-12-22, the last commit that changed the file. The values were read from the file at `main` on 2026-12-30.
- Licence: neither the file nor its folder states one, and the repository has no licence for all of its files. The file here holds the numbers and the message of the test vector, and none of the other text.

The signature is on P-256 with SHA-256. Its first nonce of RFC 6979 is n or more, so a signer has to take the second one. For a random message, that happens about once in 2^32 signatures. A script read the values from the text and recomputed both nonces and the signature with Python's integers and its `hmac` module. All matched.

| File | SHA-256 | Test cases |
|---|---|---|
| `cctv/rfc6979-p256-rejection.rsp` | `add8e57ae97ef69f8e14140abdc62a56976985b8b32c5a0e854e56db59f3bdca` | 1 |

## RFC 4231

- Origin: section 4 of <https://www.rfc-editor.org/rfc/rfc4231.txt>, the HMAC-SHA-256 value of each of the seven test cases
- Commit: none. An RFC does not change after publication.
- Licence: the RFC is Copyright (C) The Internet Society (2005) and subject to BCP 78. The file holds the keys, messages and MACs of the RFC. Its comments describe the test cases in a few words.

The file uses the layout of NIST's `HMAC.rsp` files. `Count` is the RFC's test case number. When the file was written, each MAC was recomputed with Python's `hmac` module and matched.

| File | SHA-256 | Test cases |
|---|---|---|
| `rfc/rfc4231-hmac-sha256.rsp` | `b6a0eb4b1603b12597e30e519b81f8b8869fdda2f58e46d354ad47556b5643c6` | 7 |

## RFC 5869

- Origin: appendix A of <https://www.rfc-editor.org/rfc/rfc5869.txt>, test cases 1 to 3, which are the ones for SHA-256
- Commit: none. An RFC does not change after publication.
- Licence: the RFC is Copyright (c) 2010 IETF Trust and the persons identified as the document authors, and subject to BCP 78. The file holds the inputs and outputs of the test cases, and none of the RFC's prose.

The file uses the layout of NIST's response files and the names of the RFC. `Count` is the RFC's test case number. A script read the values from the text of the RFC. It recomputed each PRK and OKM with Python's `hmac` module, and all matched.

| File | SHA-256 | Test cases |
|---|---|---|
| `rfc/rfc5869-hkdf-sha256.rsp` | `3268880d549fb2e9f28effe3b731e307ebc88831dcf5b487de0886bc8f5c535d` | 3 |

## RFC 6979

- Origin: appendix A.2.5 of <https://www.rfc-editor.org/rfc/rfc6979.txt>, the two signatures on P-256 with SHA-256
- Commit: none. An RFC does not change after publication.
- Licence: the RFC is Copyright (c) 2013 IETF Trust and the persons identified as the document authors, and subject to BCP 78. The file holds the keys, messages and numbers of the test vectors, and none of the RFC's prose.

The file uses the layout of NIST's response files and the names of the RFC. A script read the values from the text of the RFC. It recomputed the public key, the nonces and the signatures with Python's integers and its `hmac` module, and all matched.

| File | SHA-256 | Test cases |
|---|---|---|
| `rfc/rfc6979-p256-sha256.rsp` | `6e14ffcdd44e9cc2ac54b9c61c3a7906e502ee08e7a70083890ce4fddf7b0f8d` | 2 |

## RFC 8439

- Origin: <https://www.rfc-editor.org/rfc/rfc8439.txt>, the examples of sections 2.3.2, 2.4.2, 2.5.2, 2.6.2 and 2.8.2, and the test vectors of appendix A
- Commit: none. An RFC does not change after publication.
- Licence: the RFC is Copyright (c) 2018 IETF Trust and the persons identified as the document authors, and subject to BCP 78. The file holds the inputs and outputs of the test vectors, and none of the RFC's prose.

The file uses the layout of NIST's response files. `Function` tells what a test case is for: a block of the key stream of ChaCha20, encryption with ChaCha20, a tag of Poly1305, a key for Poly1305, or the whole cipher. `Section` is the place in the RFC. A script read the values from the text of the RFC and recomputed each output with Python's integers. All matched.

| File | SHA-256 | Test cases |
|---|---|---|
| `rfc/rfc8439-chacha20-poly1305.rsp` | `1ed9d524f82e7d9aeeff9e9e4f981413c3ed5df3955eac03c32f1f9e500f5c34` | 28 |

## The Internet-Draft of XChaCha20-Poly1305

- Origin: <https://www.ietf.org/archive/id/draft-irtf-cfrg-xchacha-03.txt> of 2020-01-10, the example of section 2.2.1 and the test vectors of appendix A.3
- Commit: none. A draft with a version number does not change, and this one is the last. It expired without becoming an RFC.
- Licence: the draft is Copyright (c) 2020 IETF Trust and the persons identified as the document authors, and subject to BCP 78. The file holds the inputs and outputs of the test vectors, and none of the draft's prose.

The layout is that of the RFC 8439 file, and the same script read and recomputed the values. All matched.

| File | SHA-256 | Test cases |
|---|---|---|
| `rfc/draft-irtf-cfrg-xchacha-03.rsp` | `1bed567fe28bb9d67d8d0341910313b4fcc49512c6a6c01b5f6bd8a7eedcfaf3` | 4 |

## Adding or changing a file

1. Put the published copy in this folder, without opening it in an editor that changes line endings.
2. Add or update its origin, its commit or download date, and its row above. `shasum -a 256 vectors/<file>` prints the SHA-256.
3. Count its test cases with a tool other than the build, and write the number into the row. The check exists to catch a build that drops test cases, so a number taken from the build proves nothing.
   - Wycheproof file: `jq '[.testGroups[].tests[]] | length' vectors/<file>`
   - Other JSON file, whose test cases are objects in lists: `jq '[.. | arrays | .[] | objects] | length' vectors/<file>`
   - Response file whose test cases start with `Count` or `COUNT`: `grep -ci '^count = ' vectors/<file>`
4. Run `./gradlew check`.
