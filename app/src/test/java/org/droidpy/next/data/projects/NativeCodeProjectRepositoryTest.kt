package org.droidpy.next.data.projects

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeCodeProjectRepositoryTest {
    private fun repository(): Pair<NativeCodeProjectRepository, java.io.File> {
        val root = Files.createTempDirectory("droidpy-projects-test").toFile()
        return NativeCodeProjectRepository(root) to root
    }

    @Test
    fun createsCppProjectWithCMakeLayout() {
        val (repository, root) = repository()
        val result = repository.createProject("hello-cpp", "cpp-console", 1234L)

        assertTrue(result is NativeCodeProjectRepository.CreateResult.Created)
        assertEquals(
            "cmake_minimum_required(VERSION 3.22)",
            repository.readFile("hello-cpp", "CMakeLists.txt")?.lineSequence()?.first()
        )
        assertTrue(repository.readFile("hello-cpp", "src/main.cpp").orEmpty().contains("Hello from DroidPy C++"))
        assertEquals(NativeCodeLanguage.CPP, repository.listProjects().single().language)
        root.deleteRecursively()
    }

    @Test
    fun createsRustProjectWithCargoLayout() {
        val (repository, root) = repository()
        val result = repository.createProject("hello-rust", "rust-console", 5678L)

        assertTrue(result is NativeCodeProjectRepository.CreateResult.Created)
        assertTrue(repository.readFile("hello-rust", "Cargo.toml").orEmpty().contains("name = \"hello-rust\""))
        assertTrue(repository.readFile("hello-rust", "src/main.rs").orEmpty().contains("fn main()"))
        assertEquals(NativeCodeLanguage.RUST, repository.listProjects().single().language)
        root.deleteRecursively()
    }

    @Test
    fun rejectsTraversalAndDuplicateNames() {
        val (repository, root) = repository()
        assertEquals(
            NativeCodeProjectRepository.CreateResult.InvalidName,
            repository.createProject("../outside", "cpp-console", 1L)
        )
        assertTrue(repository.createProject("safe-project", "cpp-console", 1L) is NativeCodeProjectRepository.CreateResult.Created)
        assertEquals(
            NativeCodeProjectRepository.CreateResult.AlreadyExists,
            repository.createProject("safe-project", "rust-console", 2L)
        )
        assertNull(repository.readFile("safe-project", "../outside.txt"))
        assertFalse(repository.writeFile("safe-project", "../../outside.txt", "bad"))
        root.deleteRecursively()
    }

    @Test
    fun writesNestedProjectFilesWithoutChangingProjectIdentity() {
        val (repository, root) = repository()
        repository.createProject("editable-rust", "rust-console", 9L)
        assertTrue(repository.writeFile("editable-rust", "src/lib.rs", "pub fn answer() -> u32 { 42 }"))
        assertEquals("pub fn answer() -> u32 { 42 }", repository.readFile("editable-rust", "src/lib.rs"))
        assertEquals("rust-console", repository.listProjects().single().templateId)
        root.deleteRecursively()
    }

    @Test
    fun listsNestedProjectFilesWithoutExposingInternalMetadata() {
        val (repository, root) = repository()
        repository.createProject("listed-rust", "rust-console", 10L)
        assertTrue(repository.writeFile("listed-rust", "src/lib.rs", "pub fn value() -> u32 { 7 }"))

        assertEquals(
            listOf("Cargo.toml", "README.md", "src/lib.rs", "src/main.rs"),
            repository.listFiles("listed-rust")
        )
        assertTrue(repository.listFiles("../outside").isEmpty())
        root.deleteRecursively()
    }

    @Test
    fun rejectsUnknownTemplate() {
        val (repository, root) = repository()
        assertEquals(
            NativeCodeProjectRepository.CreateResult.UnknownTemplate,
            repository.createProject("valid-name", "not-a-template", 0L)
        )
        root.deleteRecursively()
    }
}
