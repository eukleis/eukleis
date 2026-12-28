package dev.eukleis.buildlogic.vectors

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Runs the action of the task on a project that exists only in this test. */
class GenerateTestVectorsTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val project by lazy { ProjectBuilder.builder().withProjectDir(temporary.newFolder("project")).build() }
    private val output by lazy { File(project.projectDir, "generated") }

    /** A `testVectors` block over a folder with one response file and one CSV file. */
    private val testVectors: TestVectorsExtension by lazy {
        val folder = temporary.newFolder("vectors")
        File(folder, "sizes.rsp").writeText("[Keylen = 128]\n\nCount = 0\n\n[Keylen = 256]\n\nCount = 0\n")
        File(folder, "rows.csv").writeText("index,value\n0,x\n")
        project.objects.newInstance(TestVectorsExtension::class.java).also { it.directory.set(folder) }
    }

    private fun generate() {
        val task = project.tasks.register("generateTestVectors", GenerateTestVectors::class.java).get()
        task.specs.set(testVectors.specs)
        task.packageName.set("dev.eukleis.example")
        task.outputDirectory.set(output)
        task.generate()
    }

    private fun generatedFiles(): List<String> =
        output.walkTopDown().filter { it.isFile }.map { it.relativeTo(output).invariantSeparatorsPath }.sorted().toList()

    @Test
    fun `writes one file for each vector file, in the folder of the package`() {
        testVectors.rsp("keySizes", "sizes.rsp")
        testVectors.csv("rows", "rows.csv")

        generate()

        assertEquals(listOf("dev/eukleis/example/KeySizesVectors.kt", "dev/eukleis/example/RowsVectors.kt"), generatedFiles())
        val source = File(output, "dev/eukleis/example/KeySizesVectors.kt").readText()
        assertTrue(source, "\ninternal val keySizes: VectorFile by lazy {\n" in source)
        assertTrue(source, "\"F,1;G,Keylen=128;C,line 3,Count=0;G,Keylen=256;C,line 7,Count=0\"" in source)
    }

    @Test
    fun `removes what an earlier run left in the output folder`() {
        File(output, "dev/eukleis/example").mkdirs()
        File(output, "dev/eukleis/example/RemovedVectors.kt").writeText("internal val removed = 1\n")
        File(output, "dev/eukleis/other").mkdirs()
        File(output, "dev/eukleis/other/OtherVectors.kt").writeText("internal val other = 1\n")
        testVectors.csv("rows", "rows.csv")

        generate()

        assertEquals(listOf("dev/eukleis/example/RowsVectors.kt"), generatedFiles())
    }

    @Test
    fun `rejects two vector files with the same property name`() {
        testVectors.rsp("rows", "sizes.rsp")
        testVectors.csv("rows", "rows.csv")

        val error = assertThrows(GradleException::class.java) { generate() }

        assertEquals("rows.csv: another vector file already has the property name \"rows\"", error.message)
    }

    @Test
    fun `rejects a second condition on the same name`() {
        testVectors.rsp("keySizes", "sizes.rsp")
        val spec = testVectors.specs.get().single()
        spec.where("Keylen", "128")
        spec.where("Count", "0")

        val error = assertThrows(GradleException::class.java) { spec.where("Keylen", "256") }

        assertEquals(
            "sizes.rsp: where(\"Keylen\", ...) is called twice. Pass every value for a name in one call",
            error.message,
        )
    }
}
