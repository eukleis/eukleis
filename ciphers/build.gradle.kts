plugins {
    id("eukleis.library")
    id("eukleis.vectors")
}

description = "AES-256-GCM, ChaCha20-Poly1305 and XChaCha20-Poly1305 in pure Kotlin"

testVectors {
    rsp("rfc8439ChaCha20Block", "rfc/rfc8439-chacha20-poly1305.rsp") {
        where("Function", "ChaCha20 block")
    }
    rsp("rfc8439ChaCha20", "rfc/rfc8439-chacha20-poly1305.rsp") {
        where("Function", "ChaCha20")
    }
    rsp("rfc8439Poly1305", "rfc/rfc8439-chacha20-poly1305.rsp") {
        where("Function", "Poly1305")
    }
    rsp("rfc8439Poly1305Key", "rfc/rfc8439-chacha20-poly1305.rsp") {
        where("Function", "Poly1305 key")
    }
    rsp("draftHChaCha20", "rfc/draft-irtf-cfrg-xchacha-03.rsp") {
        where("Function", "HChaCha20")
    }
    rsp("draftXChaCha20", "rfc/draft-irtf-cfrg-xchacha-03.rsp") {
        where("Function", "XChaCha20")
    }
    rsp("rfc8439ChaCha20Poly1305", "rfc/rfc8439-chacha20-poly1305.rsp") {
        where("Function", "ChaCha20-Poly1305")
    }
    rsp("draftXChaCha20Poly1305", "rfc/draft-irtf-cfrg-xchacha-03.rsp") {
        where("Function", "XChaCha20-Poly1305")
    }
    wycheproof("chaCha20Poly1305Wycheproof", "wycheproof/chacha20_poly1305_test.json")
    wycheproof("xChaCha20Poly1305Wycheproof", "wycheproof/xchacha20_poly1305_test.json")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // api, so that code that depends on ciphers alone can call randomBytes of core. A
            // caller of encrypt makes the nonce with it.
            api(project(":core"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
    }
}
