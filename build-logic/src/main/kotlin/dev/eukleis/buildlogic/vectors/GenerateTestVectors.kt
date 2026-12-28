package dev.eukleis.buildlogic.vectors

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** One vector file that a module compiles into its tests. */
abstract class VectorSpec {
    /** The Kotlin property through which tests read the cases. */
    @get:Input
    abstract val propertyName: Property<String>

    /** The path of the file under the `vectors` folder. Test failures name the file by it. */
    @get:Input
    abstract val path: Property<String>

    @get:Input
    abstract val format: Property<VectorFormat>

    /** The file to read. It is at [path] under the `vectors` folder unless set otherwise. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val file: RegularFileProperty

    /** The conditions set with [where]. */
    @get:Input
    abstract val conditions: MapProperty<String, List<String>>

    /** In a CSV file, the column whose value names each case. Without it, the line number does. */
    @get:Input
    @get:Optional
    abstract val idColumn: Property<String>

    /**
     * Keeps only the cases that have one of [values] under [name], as a field of their own or as
     * a parameter of their group. A list, such as the `flags` of a Wycheproof case, has a value
     * when one of its elements is that value.
     *
     * Calls with different names keep the cases that meet every condition. A second call with the
     * same [name] is an error, and so is a value that no case of the file has.
     */
    fun where(name: String, vararg values: String) {
        if (name in conditions.get()) {
            throw GradleException("${path.get()}: where(\"$name\", ...) is called twice. Pass every value for a name in one call")
        }
        conditions.put(name, values.toList())
    }
}

/**
 * Converts vector files to Kotlin source for the `commonTest` source set.
 *
 * Each file becomes one Kotlin file that declares one property. The task fails when a file has no
 * test case or none that meets its conditions, so that a test cannot pass by running nothing.
 */
@CacheableTask
abstract class GenerateTestVectors : DefaultTask() {
    @get:Nested
    abstract val specs: ListProperty<VectorSpec>

    /** The package of the generated properties. */
    @get:Input
    abstract val packageName: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val root = outputDirectory.get().asFile
        root.deleteRecursively()
        val directory = root.resolve(packageName.get().replace('.', '/'))
        directory.mkdirs()

        val names = HashSet<String>()
        for (spec in specs.get()) {
            val name = spec.propertyName.get()
            val path = spec.path.get()
            if (!names.add(name)) throw GradleException("$path: another vector file already has the property name \"$name\"")

            val request = VectorRequest(path, spec.format.get(), spec.conditions.get(), spec.idColumn.orNull)
            val vectors = readVectors(request, spec.file.get().asFile.readText())
            val fileName = name.replaceFirstChar { it.uppercase() } + "Vectors.kt"
            directory.resolve(fileName).writeText(vectorSource(packageName.get(), name, path, vectors))
        }
    }
}
