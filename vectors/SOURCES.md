# Test vector sources

The files in this folder are copies of published test vectors. The build compiles them into the tests, see [Test vectors](../docs/test-vectors.md).

A file outside `rfc/` has the same bytes as the published file. A file in `rfc/` holds values from the text of an RFC, because the RFC has no file to copy.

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
| `wycheproof/hkdf_sha256_test.json` | `bb2b462a38b251cb52a2aede706d6d4b62b26864f4e80c95497507ddb07c5f1e` | 86 |
| `wycheproof/hmac_sha256_test.json` | `2d201cfa61d1bf95e6f5d07d96634b4a348b31e8eaa277ad7c8d09677b7a743f` | 174 |
| `wycheproof/xchacha20_poly1305_test.json` | `a79de072571b90eb40c3a63ce0c7f75dcb4b62323c8870228e1f61dcc61d63a9` | 315 |

## NIST CAVP

- Origin: three archives of NIST's Cryptographic Algorithm Validation Program, the first two downloaded on 2026-12-28 and the third on 2026-12-29:
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/shs/shabytetestvectors.zip>, SHA-256 `929ef80b7b3418aca026643f6f248815913b60e01741a44bba9e118067f4c9b8`, for the `SHA256` files
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/mac/gcmtestvectors.zip>, SHA-256 `f9fc479e134cde2980b3bb7cddbcb567b2cd96fd753835243ed067699f26a023`, for the `gcm` files
  - <https://csrc.nist.gov/CSRC/media/Projects/Cryptographic-Algorithm-Validation-Program/documents/dss/186-4ecdsatestvectors.zip>, SHA-256 `fe47cc92b4cee418236125c9ffbcd9bb01c8c34e74a4ba195d954bcb72824752`, for `KeyPair.rsp`
- Commit: none. NIST publishes the archives without version numbers. The first lines of each file give its CAVS version and the date NIST generated it.
- Licence: the files state none. NIST is an agency of the United States government, and 17 U.S.C. 105 gives works of that government no copyright protection in the United States.

`SHA256Monte.rsp` counts as 101 test cases: the seed, then the 100 checkpoints. `KeyPair.rsp` counts as 165: ten key pairs for each of 15 curves, and a line `N = 10` for each curve, which the build reads as a test case of its own.

| File | SHA-256 | Test cases |
|---|---|---|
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

## Adding or changing a file

1. Put the published copy in this folder, without opening it in an editor that changes line endings.
2. Add or update its origin, its commit or download date, and its row above. `shasum -a 256 vectors/<file>` prints the SHA-256.
3. Count its test cases with a tool other than the build, and write the number into the row. The check exists to catch a build that drops test cases, so a number taken from the build proves nothing.
   - Wycheproof file: `jq '[.testGroups[].tests[]] | length' vectors/<file>`
   - Response file whose test cases start with `Count`: `grep -c '^Count = ' vectors/<file>`
4. Run `./gradlew check`.
