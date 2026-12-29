plugins {
    id("eukleis.library")
    id("eukleis.vectors")
}

description = "SHA-256, HMAC-SHA256 and HKDF-SHA256 in pure Kotlin"

testVectors {
    rsp("sha256ShortMsg", "nist-cavp/SHA256ShortMsg.rsp")
    rsp("sha256LongMsg", "nist-cavp/SHA256LongMsg.rsp")
    rsp("sha256Monte", "nist-cavp/SHA256Monte.rsp")
    rsp("hmacSha256Rfc4231", "rfc/rfc4231-hmac-sha256.rsp")
    wycheproof("hmacSha256Wycheproof", "wycheproof/hmac_sha256_test.json")
    rsp("hkdfSha256Rfc5869", "rfc/rfc5869-hkdf-sha256.rsp")
    wycheproof("hkdfSha256Wycheproof", "wycheproof/hkdf_sha256_test.json")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // api, so that code that depends on hashes alone can call equalBytes of core. A
            // caller compares an HMAC tag with it.
            api(project(":core"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
    }
}
