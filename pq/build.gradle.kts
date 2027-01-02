plugins {
    id("eukleis.library")
    id("eukleis.vectors")
}

description = "ML-KEM, the key encapsulation of FIPS 203 against quantum computers, in pure Kotlin"

testVectors {
    for (size in listOf(512, 768, 1024)) {
        wycheproof("mlKem${size}Wycheproof", "wycheproof/mlkem_${size}_test.json")
        wycheproof("mlKem${size}EncapsulationWycheproof", "wycheproof/mlkem_${size}_encaps_test.json")
        wycheproof("mlKem${size}SeedWycheproof", "wycheproof/mlkem_${size}_keygen_seed_test.json")
    }
    // NIST's files have the layout of Wycheproof.
    wycheproof("mlKemKeyGenerationAcvp", "nist-acvp/ML-KEM-keyGen-FIPS203.json")
    wycheproof("mlKemAcvp", "nist-acvp/ML-KEM-encapDecap-FIPS203.json") {
        // Without decapsulationKeyCheck: Eukleis reads no expanded decapsulation key.
        where("function", "encapsulation", "decapsulation", "encapsulationKeyCheck")
    }
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // api, so that code that depends on pq alone can call equalBytes of core and hkdfSha256
            // of hashes. A caller compares seeds with the first, and derives keys with the second.
            api(project(":core"))
            api(project(":hashes"))
        }
        commonTest.dependencies {
            implementation(project(":testkit"))
        }
    }
}
