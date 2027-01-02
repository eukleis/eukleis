plugins {
    id("eukleis.multiplatform")
    id("eukleis.vectors")
}

description = "Test helpers shared by the other modules. Not published."

// Files of each format, for the tests of VectorFile itself.
testVectors {
    rsp("sha256ShortMsg", "nist-cavp/SHA256ShortMsg.rsp")
    wycheproof("hmacSha256Wycheproof", "wycheproof/hmac_sha256_test.json")
    csv("bip340", "bip-340/test-vectors.csv") {
        idColumn = "index"
    }
    rsp("aes256GcmDecrypt", "nist-cavp/gcmDecrypt256.rsp") {
        where("IVlen", "96")
        where("Taglen", "128")
    }
    // The next two are not published files.
    // Values with characters that the generated code has to escape.
    csv("oddCharacters", "odd-characters.csv") {
        file = layout.projectDirectory.file("src/commonTest/vectors/odd-characters.csv")
        idColumn = "id"
    }
    // Lists of two, one and no elements. No pinned file of this size has all three.
    wycheproof("flagLists", "flag-lists.json") {
        file = layout.projectDirectory.file("src/commonTest/vectors/flag-lists.json")
    }
}

kotlin {
    // leftovers.def in src/nativeInterop/cinterop reads what C code leaves on the stack and in registers.
    for (target in listOf(linuxX64(), linuxArm64(), macosArm64(), iosArm64(), iosSimulatorArm64())) {
        target.compilations.getByName("main").cinterops.create("leftovers")
    }
}
