# Test vector sources

The files in this folder are copies of published test vectors. The build compiles them into the tests, see [Test vectors](../docs/test-vectors.md).

A file in `rfc/` and in `nist-examples/`, and the file `cctv/rfc6979-p256-rejection.rsp`, hold values from a published text, because the publisher has no data file to copy. The file in `keccak-team/` holds a part of the test cases of a published file. Every other file has the same bytes as the published file.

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
| `wycheproof/ed25519_test.json` | `ea80ffebac085e21cb9d3e903e7fa2b448d96702da5b31f061d0b83b430b74b3` | 210 |
| `wycheproof/hkdf_sha256_test.json` | `bb2b462a38b251cb52a2aede706d6d4b62b26864f4e80c95497507ddb07c5f1e` | 86 |
| `wycheproof/hmac_sha256_test.json` | `2d201cfa61d1bf95e6f5d07d96634b4a348b31e8eaa277ad7c8d09677b7a743f` | 174 |
| `wycheproof/mlkem_1024_encaps_test.json` | `da41e8daf57e40a6b334a722e3f56067817352f5583fdb2434da1a2cd611358e` | 269 |
| `wycheproof/mlkem_1024_keygen_seed_test.json` | `cd9241bf5d65a78e005866ea2c660615c17f50caa9afc2b96fd1573cc65617b5` | 100 |
| `wycheproof/mlkem_1024_test.json` | `17c5b764d78c05522f1980fcb41d82add573f11de5d13004ae0b83bf46d9c43a` | 202 |
| `wycheproof/mlkem_512_encaps_test.json` | `85a69664f2e8243f5085f01fb22f9635b100b16a8935cf2b2ac94c127511a20c` | 261 |
| `wycheproof/mlkem_512_keygen_seed_test.json` | `877ae6f5550d0e802086e5812bdbd23c16afa31cd3bff9669cd9661d3fbf2d85` | 100 |
| `wycheproof/mlkem_512_test.json` | `18bc5455d5bf8226b3ab1d1deb51f3ed7c44b3d90039eb25416d40fa77e76f20` | 200 |
| `wycheproof/mlkem_768_encaps_test.json` | `9d4381f94c40853bba430245b94968b7390d9175aacd9f1ae4e250a71c78b713` | 265 |
| `wycheproof/mlkem_768_keygen_seed_test.json` | `fde5abe284396f4cb3c4610b90d680f0b57782e94c3365c97aee59e24881ebe4` | 100 |
| `wycheproof/mlkem_768_test.json` | `c59c067ae794c343df575dd90f6f7458f51881b11a22d6e9d8677c8d9ee21e90` | 201 |
| `wycheproof/x25519_test.json` | `35c3f5231cf25cc640b524d403461deee9e49441d5d915a3a25b2c8ff5adbe7d` | 518 |
| `wycheproof/xchacha20_poly1305_test.json` | `a79de072571b90eb40c3a63ce0c7f75dcb4b62323c8870228e1f61dcc61d63a9` | 315 |

## NIST ACVP

- Origin: <https://github.com/usnistgov/ACVP-Server>, the file `internalProjection.json` of the folder `gen-val/json-files/<name>/`, where `<name>` is the name of the file here
- Commit: `c719d09ba78c58c8a2083f0967c23fafb2e088bc` of 2026-12-01, the release 1.1.0.44
- Licence: NIST's own notice, which allows copies that keep it. `nist-acvp/LICENSE` holds it. The text is the section "License" of `README.md` from the same commit.

These are the examples of the Automated Cryptographic Validation Protocol. `internalProjection.json` holds the inputs and the results together. The layout is that of a Wycheproof file.

| File | SHA-256 | Test cases |
|---|---|---|
| `nist-acvp/LICENSE` | `8e6833bd6bd35dadd415147ba53a8eca4c3d31c53cb589e97abba6a4efd5b953` | - |
| `nist-acvp/ML-KEM-encapDecap-FIPS203.json` | `42d4cf0816c9998fd43259ffd28773944be096a94dff2140346fa3f6de75f055` | 165 |
| `nist-acvp/ML-KEM-keyGen-FIPS203.json` | `1708c2d54d17a53577cd56694c002ef7a6687baaf05d567a077fee770a56d713` | 75 |

## NIST CAVP

- Origin: six archives of NIST's Cryptographic Algorithm Validation Program, the first two downloaded on 2026-12-28, the third on 2026-12-29, the fourth on 2026-12-30 and the last two on 2026-12-31:
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/shs/shabytetestvectors.zip>, SHA-256 `929ef80b7b3418aca026643f6f248815913b60e01741a44bba9e118067f4c9b8`, for the `SHA256` and `SHA512` files
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/mac/gcmtestvectors.zip>, SHA-256 `f9fc479e134cde2980b3bb7cddbcb567b2cd96fd753835243ed067699f26a023`, for the `gcm` files
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/dss/186-4ecdsatestvectors.zip>, SHA-256 `fe47cc92b4cee418236125c9ffbcd9bb01c8c34e74a4ba195d954bcb72824752`, for `KeyPair.rsp`
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/aes/KAT_AES.zip>, SHA-256 `a203b16c9246b2ebae31dee5de21a606be80cf78ceabaca37150236fa098eb60`, for the `ECB` files
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/sha3/sha-3bytetestvectors.zip>, SHA-256 `cd07701af2e47f5cc889d642528b4bf11f8b6eb55797c7307a96828ed8d8fc8c`, for the `SHA3` files
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/sha3/shakebytetestvectors.zip>, SHA-256 `debfebc3157b3ceea002b84ca38476420389a3bf7e97dc5f53ea4689a16de4c7`, for the `SHAKE` files
- Commit: none. NIST publishes the archives without version numbers. The first lines of each file give its CAVS version and the date NIST generated it.
- Licence: the files state none. NIST is an agency of the United States government, and 17 U.S.C. 105 gives works of that government no copyright protection in the United States.

Each file whose name ends with `Monte` counts as 101 test cases: the seed, then the 100 checkpoints. The archives have a file of long messages for each SHA-3 and SHAKE function, and here is only the smallest, `SHA3_512LongMsg.rsp`. All these functions share the code that takes in the blocks of a message. `KeyPair.rsp` counts as 165: ten key pairs for each of 15 curves, and a line `N = 10` for each curve, which the build reads as a test case of its own.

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
| `nist-cavp/SHA3_224Monte.rsp` | `d6b61e4fabc9b5f12770b2a6060915086b4f8814ef0ba594bbc1ef56f7a993c3` | 101 |
| `nist-cavp/SHA3_224ShortMsg.rsp` | `c2c57e8090b270a7ca154602803c8a30859e737ca65729701df02080dd6c75fd` | 145 |
| `nist-cavp/SHA3_256Monte.rsp` | `0b387d75eb7bb96070007ae570601675d4527f50295f41c9d0fbc6c03ec48ca4` | 101 |
| `nist-cavp/SHA3_256ShortMsg.rsp` | `e75b1ded16e9862eaaef9ad9b89402b9832f86fe818292634b2e54dc6b3540ff` | 137 |
| `nist-cavp/SHA3_384Monte.rsp` | `1de2e1a352d4f53412bd2236c39125da802ec3f4f89f65cef1837e7e3ff6a5c9` | 101 |
| `nist-cavp/SHA3_384ShortMsg.rsp` | `0e15aa35474c85084a0a1682c28ae9d4ebde61daa130ea0b408f51a1e9ec3150` | 105 |
| `nist-cavp/SHA3_512LongMsg.rsp` | `142aab2fc0fd41809b1efdf48819e4f863985fb8d5cb30694acf7c8e7080d20e` | 100 |
| `nist-cavp/SHA3_512Monte.rsp` | `2e07ae80620d566a77f4c3cb2d5b465454100b3984e7e661030c942db9804c89` | 101 |
| `nist-cavp/SHA3_512ShortMsg.rsp` | `f73a39d8091d58c9225cfad8e6d8cfa3e8d67532c7029bf376baef0d0d86d5b6` | 73 |
| `nist-cavp/SHA512LongMsg.rsp` | `b1f3f05d5c209777954d49521d7ea1349447c36a0c52849e044bc397a27dd410` | 128 |
| `nist-cavp/SHA512Monte.rsp` | `8ca78659286c2f01667a98fc7accd32fc171ae7b24ac00f1a8ce6b77770247fa` | 101 |
| `nist-cavp/SHA512ShortMsg.rsp` | `e53a36c03609e5a3e3cc4b6e117a499db7864c23ec825c6cec99503a45f40764` | 129 |
| `nist-cavp/SHAKE128Monte.rsp` | `78b0e751fd8c8eb455ec8f98debb2f2c2e39f04f5241850e190326238baf83dc` | 101 |
| `nist-cavp/SHAKE128ShortMsg.rsp` | `c7384e3f84247d90e6b0af9ac618a968bb65f5dcbe9c2ee7e8a66475c551764b` | 337 |
| `nist-cavp/SHAKE128VariableOut.rsp` | `56ac04dd47c8063bdd08fd7744aef55c22c22946d722012460703bcae0b2583f` | 1126 |
| `nist-cavp/SHAKE256Monte.rsp` | `95e5929344f4309e70f16e42620bd393d7a69b3f2577231ff5adcda1b395c6c8` | 101 |
| `nist-cavp/SHAKE256ShortMsg.rsp` | `a21dd9180a0f0139fa8d4056919f8194ddaca2f36dc5aafa70723682099d64f5` | 273 |
| `nist-cavp/SHAKE256VariableOut.rsp` | `90fb72336900b22284477b76d0868fc2822ae42a114079c6c8a7fbda12eb52ca` | 1246 |
| `nist-cavp/gcmDecrypt256.rsp` | `ed318735a517d5a85c82d2846c23dcf56e57a352fb0f0a163d9e7617a7bd12ad` | 7875 |
| `nist-cavp/gcmEncryptExtIV256.rsp` | `4448b4998c3f58cd9f5542ddf7c573189a721ff3d3ac24cd5177bb4910a787f8` | 7875 |

## NIST's examples

- Origin: four documents in <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Standards-and-Guidelines/documents/examples/>, downloaded on 2026-12-31:
  - `SHAKE128_Msg0.pdf`, SHA-256 `3013d904e0f6cebc8dad6393cbf3eed4d1a537b3b3dc5e7b48552ff597942974`
  - `SHAKE128_Msg1600.pdf`, SHA-256 `437f905d9790ce7a18625b396ba57c6118bb46d1542ec3cf1d46faac23c261ef`
  - `SHAKE256_Msg0.pdf`, SHA-256 `d736c1a93eb6440e1e6b640402e31ea5258281b2b9237f84ea0ba4186518fc59`
  - `SHAKE256_Msg1600.pdf`, SHA-256 `f4226f5c72914e5d2b331812c5973d8d685c8af1ccb97c2a3a2fd1c02fd173d1`
- Commit: none. The documents have no version numbers.
- Licence: the documents state none. NIST is an agency of the United States government, and 17 U.S.C. 105 gives works of that government no copyright protection in the United States.

Each example has 512 bytes of output, which is three or four blocks. The longest output of SHAKE128 in the files of the validation program has 140 bytes, and a block has 168. The files use the layout of NIST's response files. A script read the message and the output from the text of each document and recomputed the output with Python's `hashlib`. All matched.

| File | SHA-256 | Test cases |
|---|---|---|
| `nist-examples/shake128.rsp` | `378614c8f1201c45c82007c824dbc8c5dd25b72490039f3ba9c8ad5c1161e1ea` | 2 |
| `nist-examples/shake256.rsp` | `6373800f487964d2d6c7d2f5c9123104a08d7972ea73226c8d5da69e02c392be` | 2 |

## The Keccak Team

- Origin: <https://keccak.team/obsolete/KeccakKAT-3.zip>, SHA-256 `af92d22d23527a0d168a6bbe70b28c840a43bba5bcea828a6d9a5e7ad79378ce`, file `KeccakKAT/ShortMsgKAT_256.txt`, downloaded on 2026-12-31
- Commit: none. The archive has the test vectors of Keccak as the team submitted it to NIST's SHA-3 competition in 2011.
- Licence: neither the file nor the archive states one. The file here holds the numbers of the test cases, and none of the other text.

NIST has no test vectors for Keccak-256, because the SHA-3 standard uses another padding than the submission. The published file has messages of 0 to 2,047 bits. The file here has the 256 of them that consist of whole bytes, from 0 to 255 bytes, in the layout of NIST's response files. A script took them from the published file and recomputed each digest with Python's integers. All matched.

| File | SHA-256 | Test cases |
|---|---|---|
| `keccak-team/keccak256.rsp` | `e94c944da3f4240b165a2b45c4558751c4bdd07a3f2672da66a2446c2552ef67` | 256 |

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

### Edge cases of Ed25519

- Origin: the same repository, file `ed25519/ed25519vectors.json`
- Commit: `0fb2c3b5dc50437ce3272abcbec7567dde497047` of 2023-04-01, the last commit that changed the file
- Licence: BSD-3-Clause. `cctv/ed25519/LICENSE` is the copy from the same commit.

In all cases but one, the public key, or R of the signature, or both have a small order or a part with a small order. The `flags` of a case tell which, and whether the encoding of a point is the one of RFC 8032. ZIP 215 accepts each signature whose flags do not contain `reencoded_k`. With that flag, the signer hashed other bytes than those of the signature. The ed25519-zebra library and the Go package ed25519consensus test 196 such signatures, and this file extends that idea.

| File | SHA-256 | Test cases |
|---|---|---|
| `cctv/ed25519/LICENSE` | `9fe727c21f00a770a683a4c8491bf24203ec839628bad09b026258c5afc17076` | - |
| `cctv/ed25519/ed25519vectors.json` | `b38e84caf3e7e89170ff520292dbeae421b0a794c27408ce5ce973018fe3d7f9` | 914 |

## ed25519-speccheck

- Origin: <https://github.com/novifinancial/ed25519-speccheck>, file `cases.json`
- Commit: `5e4bfc4542293286e9ad3cb2b805badee00503de` of 2020-10-12, the last commit that changed the file
- Licence: Apache-2.0. `ed25519-speccheck/LICENSE` is the copy from the same commit.

These are the 12 signatures of "Taming the many EdDSAs" by Chalkias, Garillot and Nikolaenko, <https://eprint.iacr.org/2020/1244>, on which the libraries of 2020 gave different answers. The file holds no expected results. The `README.md` of the repository describes each case.

| File | SHA-256 | Test cases |
|---|---|---|
| `ed25519-speccheck/LICENSE` | `c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4` | - |
| `ed25519-speccheck/cases.json` | `08e47a36d9aead288664930505584f353fff113ab854f2800db1e4f5b3540450` | 12 |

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

## RFC 7748

- Origin: <https://www.rfc-editor.org/rfc/rfc7748.txt>, the test vectors for X25519 of sections 5.2 and 6.1
- Commit: none. An RFC does not change after publication.
- Licence: the RFC is Copyright (c) 2016 IETF Trust and the persons identified as the document authors, and subject to BCP 78. The file holds the inputs and outputs of the test vectors. Its comments describe them in a few words.

The file uses the layout of NIST's response files. `Function` tells what a test case is for: one call of X25519, the result after a number of calls, or a key exchange. `Section` is the place in the RFC. A script read the values from the text of the RFC and recomputed them with Python's integers, all but the result after 1,000,000 calls, which takes too long. They matched. The tests leave that one result out too.

| File | SHA-256 | Test cases |
|---|---|---|
| `rfc/rfc7748-x25519.rsp` | `45286cd3cd96b72eb9c8cba1d2270fafb56e43b81a5af321bcd0e29603c1c0ae` | 6 |

## RFC 8032

- Origin: <https://www.rfc-editor.org/rfc/rfc8032.txt>, the test vectors for Ed25519 of section 7.1
- Commit: none. An RFC does not change after publication.
- Licence: the RFC is Copyright (c) 2017 IETF Trust and the persons identified as the document authors, and subject to BCP 78. The file holds the inputs and outputs of the test vectors, and none of the RFC's prose.

The file uses the layout of NIST's response files. A script read the values from the text of the RFC and recomputed each public key and signature with Python's integers and its `hashlib` module. All matched.

| File | SHA-256 | Test cases |
|---|---|---|
| `rfc/rfc8032-ed25519.rsp` | `5101a011a8446d7cf6ffbf1a4d335ce71656d6ffabae5b7c427141a4c23d063a` | 5 |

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
   - Response file whose test cases start with `Count` or `COUNT`: `grep -ci '^count = ' vectors/<file>`. In a Monte Carlo file, the seed before the first `COUNT` is one more case.
   - Response file whose test cases start with `Len`: `grep -c '^Len = ' vectors/<file>`
4. Run `./gradlew check`.
