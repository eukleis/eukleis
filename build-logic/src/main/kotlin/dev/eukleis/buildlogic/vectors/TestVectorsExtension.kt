package dev.eukleis.buildlogic.vectors

import org.gradle.api.Action
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import javax.inject.Inject

/**
 * The `testVectors` block of a module's build script: the vector files that its tests use.
 *
 * ```
 * testVectors {
 *     wycheproof("hmacSha256Wycheproof", "wycheproof/hmac_sha256_test.json")
 *     rsp("aes256GcmDecrypt", "nist-cavp/gcmDecrypt256.rsp") {
 *         where("IVlen", "96")
 *     }
 * }
 * ```
 *
 * The first argument is the name of the generated property, and the second is the path of the
 * file under [directory].
 */
abstract class TestVectorsExtension @Inject constructor(private val objects: ObjectFactory) {
    /** The folder that holds the vector files. */
    abstract val directory: DirectoryProperty

    /** The package of the generated properties. */
    abstract val packageName: Property<String>

    /** The files declared so far. */
    abstract val specs: ListProperty<VectorSpec>

    /** A JSON file in the layout of Project Wycheproof. */
    fun wycheproof(propertyName: String, path: String, configure: Action<in VectorSpec> = Action {}) {
        add(VectorFormat.WYCHEPROOF, propertyName, path, configure)
    }

    /**
     * A JSON file whose test cases are objects in lists, such as the file of tiny-secp256k1.
     * The parameter `list` of a case is the path of its list, such as `invalid.sign`.
     */
    fun jsonLists(propertyName: String, path: String, configure: Action<in VectorSpec> = Action {}) {
        add(VectorFormat.JSON_LISTS, propertyName, path, configure)
    }

    /** A NIST CAVP response file, or a file written in that layout. */
    fun rsp(propertyName: String, path: String, configure: Action<in VectorSpec> = Action {}) {
        add(VectorFormat.RSP, propertyName, path, configure)
    }

    /** Comma-separated values under a header row. */
    fun csv(propertyName: String, path: String, configure: Action<in VectorSpec> = Action {}) {
        add(VectorFormat.CSV, propertyName, path, configure)
    }

    private fun add(format: VectorFormat, propertyName: String, path: String, configure: Action<in VectorSpec>) {
        val spec = objects.newInstance(VectorSpec::class.java)
        spec.propertyName.set(propertyName)
        spec.path.set(path)
        spec.format.set(format)
        spec.file.convention(directory.file(path))
        configure.execute(spec)
        specs.add(spec)
    }
}
