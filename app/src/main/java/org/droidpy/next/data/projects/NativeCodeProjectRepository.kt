package org.droidpy.next.data.projects

import java.io.File
import java.io.IOException
import java.util.UUID

enum class NativeCodeLanguage(val id: String) {
    CPP("cpp"),
    RUST("rust");

    companion object {
        fun fromId(value: String): NativeCodeLanguage? = entries.firstOrNull { it.id == value }
    }
}

data class NativeCodeProjectTemplate(
    val id: String,
    val language: NativeCodeLanguage,
    val displayName: String,
    val description: String,
    val files: Map<String, String>,
    val requiredPackages: List<String>,
    val buildCommand: String,
    val runCommand: String
) {
    fun buildCommand(projectName: String): String = buildCommand.replace("@PROJECT_NAME@", projectName)
    fun runCommand(projectName: String): String = runCommand.replace("@PROJECT_NAME@", projectName)
}

data class NativeCodeProject(
    val name: String,
    val language: NativeCodeLanguage,
    val templateId: String,
    val createdAtMillis: Long,
    val directory: File
)

object NativeCodeProjectTemplates {
    val all: List<NativeCodeProjectTemplate> = listOf(
        NativeCodeProjectTemplate(
            id = "cpp-console",
            language = NativeCodeLanguage.CPP,
            displayName = "C++ 控制台專案",
            description = "C++20 + CMake，適合多檔案原生程式。",
            files = linkedMapOf(
                "CMakeLists.txt" to """cmake_minimum_required(VERSION 3.22)
project(@PROJECT_NAME@ LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_executable(@PROJECT_NAME@ src/main.cpp)
""",
                "src/main.cpp" to """#include <iostream>

int main() {
    std::cout << "Hello from DroidPy C++!" << std::endl;
    return 0;
}
""",
                "README.md" to """# @PROJECT_NAME@

DroidPy C++20 console project.

Build:
  cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Debug
  cmake --build build --parallel 1

Run:
  ./build/@PROJECT_NAME@
"""
            ),
            requiredPackages = listOf("clang", "cmake", "ninja"),
            buildCommand = "cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Debug && cmake --build build --parallel 1",
            runCommand = "./build/@PROJECT_NAME@"
        ),
        NativeCodeProjectTemplate(
            id = "rust-console",
            language = NativeCodeLanguage.RUST,
            displayName = "Rust 控制台專案",
            description = "Rust 2021 + Cargo，適合命令列工具與原生程式。",
            files = linkedMapOf(
                "Cargo.toml" to """[package]
name = "@PROJECT_NAME@"
version = "0.1.0"
edition = "2021"

[dependencies]
""",
                "src/main.rs" to """fn main() {
    println!("Hello from DroidPy Rust!");
}
""",
                "README.md" to """# @PROJECT_NAME@

DroidPy Rust console project.

Build:
  cargo build

Run:
  cargo run
"""
            ),
            requiredPackages = listOf("rust", "clang"),
            buildCommand = "cargo build",
            runCommand = "cargo run"
        )
    )

    fun find(id: String): NativeCodeProjectTemplate? = all.firstOrNull { it.id == id }
}

/**
 * Stores standalone C++/Rust projects outside the legacy Python snapshot.
 *
 * A project is a real directory tree so Cargo's src/ layout and CMake's
 * multi-file layout are preserved. The Python workspace format remains
 * unchanged and continues to own .py scripts only.
 */
class NativeCodeProjectRepository(private val projectsDirectory: File) {
    sealed interface CreateResult {
        data class Created(val project: NativeCodeProject) : CreateResult
        data object InvalidName : CreateResult
        data object UnknownTemplate : CreateResult
        data object AlreadyExists : CreateResult
        data class Failed(val reason: String) : CreateResult
    }

    fun createProject(name: String, templateId: String, createdAtMillis: Long): CreateResult {
        val safeName = name.trim()
        if (!isValidProjectName(safeName)) return CreateResult.InvalidName
        val template = NativeCodeProjectTemplates.find(templateId) ?: return CreateResult.UnknownTemplate

        return try {
            ensureRoot()
            val root = projectsDirectory.canonicalFile
            val target = File(root, safeName)
            if (target.exists() || java.nio.file.Files.isSymbolicLink(target.toPath())) {
                return CreateResult.AlreadyExists
            }

            val staging = File(root, ".creating-${UUID.randomUUID()}")
            if (!staging.mkdir()) return CreateResult.Failed("Cannot create staging directory")
            try {
                val stagingCanonical = staging.canonicalFile
                template.files.forEach { (relativePath, rawContent) ->
                    val output = resolveInside(stagingCanonical, relativePath)
                        ?: throw IOException("Unsafe project path: $relativePath")
                    val parent = output.parentFile ?: throw IOException("Missing parent directory")
                    if (!parent.exists() && !parent.mkdirs()) {
                        throw IOException("Cannot create project directory: $relativePath")
                    }
                    if (!output.createNewFile()) throw IOException("Project file already exists: $relativePath")
                    output.writeText(rawContent.replace("@PROJECT_NAME@", safeName), Charsets.UTF_8)
                }
                File(stagingCanonical, ".droidpy-project").writeText(
                    "schema=1\nname=$safeName\nlanguage=${template.language.id}\ntemplate=${template.id}\ncreatedAt=$createdAtMillis\n",
                    Charsets.UTF_8
                )
                if (!staging.renameTo(target)) throw IOException("Cannot finalize project directory")
            } catch (error: Exception) {
                staging.deleteRecursively()
                throw error
            }

            CreateResult.Created(
                NativeCodeProject(safeName, template.language, template.id, createdAtMillis, target.canonicalFile)
            )
        } catch (error: Exception) {
            CreateResult.Failed(error.message ?: error.javaClass.simpleName)
        }
    }

    fun listProjects(): List<NativeCodeProject> {
        if (!projectsDirectory.isDirectory || java.nio.file.Files.isSymbolicLink(projectsDirectory.toPath())) {
            return emptyList()
        }
        val root = try { projectsDirectory.canonicalFile } catch (_: Exception) { return emptyList() }
        return projectsDirectory.listFiles().orEmpty().mapNotNull { directory ->
            if (!directory.isDirectory || java.nio.file.Files.isSymbolicLink(directory.toPath())) return@mapNotNull null
            val canonical = try { directory.canonicalFile } catch (_: Exception) { return@mapNotNull null }
            if (!canonical.path.startsWith(root.path + File.separator)) return@mapNotNull null
            val marker = File(canonical, ".droidpy-project")
            if (!marker.isFile || java.nio.file.Files.isSymbolicLink(marker.toPath())) return@mapNotNull null
            val values = try {
                marker.readLines(Charsets.UTF_8).mapNotNull { line ->
                    val split = line.indexOf('=')
                    if (split <= 0) null else line.substring(0, split) to line.substring(split + 1)
                }.toMap()
            } catch (_: Exception) {
                return@mapNotNull null
            }
            if (!isValidProjectName(directory.name) ||
                values["schema"] != "1" || values["name"] != directory.name
            ) return@mapNotNull null
            val language = NativeCodeLanguage.fromId(values["language"].orEmpty()) ?: return@mapNotNull null
            val templateId = values["template"].orEmpty()
            if (NativeCodeProjectTemplates.find(templateId)?.language != language) return@mapNotNull null
            NativeCodeProject(
                directory.name,
                language,
                templateId,
                values["createdAt"]?.toLongOrNull() ?: 0L,
                canonical
            )
        }.sortedByDescending { it.createdAtMillis }
    }

    /** Lists regular project files using safe relative paths; internal metadata is never exposed. */
    fun listFiles(projectName: String): List<String> {
        if (!isValidProjectName(projectName)) return emptyList()
        val root = try {
            File(projectsDirectory.canonicalFile, projectName).canonicalFile
        } catch (_: Exception) {
            return emptyList()
        }
        if (!root.isDirectory || java.nio.file.Files.isSymbolicLink(root.toPath())) return emptyList()
        val marker = File(root, ".droidpy-project")
        if (!marker.isFile || java.nio.file.Files.isSymbolicLink(marker.toPath())) return emptyList()

        return root.walkTopDown()
            .onEnter { directory -> !java.nio.file.Files.isSymbolicLink(directory.toPath()) }
            .filter { file ->
                file.isFile &&
                    file != marker &&
                    !java.nio.file.Files.isSymbolicLink(file.toPath()) &&
                    runCatching { file.canonicalPath.startsWith(root.path + File.separator) }.getOrDefault(false)
            }
            .map { file -> file.relativeTo(root).invariantSeparatorsPath }
            .sorted()
            .toList()
    }

    fun readFile(projectName: String, relativePath: String): String? {
        val file = resolveProjectFile(projectName, relativePath) ?: return null
        if (!file.isFile || java.nio.file.Files.isSymbolicLink(file.toPath())) return null
        return try { file.readText(Charsets.UTF_8) } catch (_: Exception) { null }
    }

    fun writeFile(projectName: String, relativePath: String, content: String): Boolean {
        val file = resolveProjectFile(projectName, relativePath) ?: return false
        return try {
            val parent = file.parentFile ?: return false
            if (!parent.exists() && !parent.mkdirs()) return false
            val canonicalRoot = File(projectsDirectory.canonicalFile, projectName).canonicalFile
            if (!file.canonicalPath.startsWith(canonicalRoot.path + File.separator)) return false
            if (java.nio.file.Files.isSymbolicLink(file.toPath())) return false
            val temp = File(parent, ".${file.name}.${UUID.randomUUID()}.tmp")
            try {
                if (!temp.createNewFile()) return false
                temp.writeText(content, Charsets.UTF_8)
                try {
                    java.nio.file.Files.move(
                        temp.toPath(), file.toPath(),
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING
                    )
                } catch (_: Exception) {
                    java.nio.file.Files.move(
                        temp.toPath(), file.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING
                    )
                }
            } finally {
                temp.delete()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveProjectFile(projectName: String, relativePath: String): File? {
        if (!isValidProjectName(projectName)) return null
        val root = try { File(projectsDirectory.canonicalFile, projectName).canonicalFile } catch (_: Exception) { return null }
        if (!root.isDirectory || java.nio.file.Files.isSymbolicLink(root.toPath())) return null
        val marker = File(root, ".droidpy-project")
        if (!marker.isFile || java.nio.file.Files.isSymbolicLink(marker.toPath())) return null
        return resolveInside(root, relativePath)
    }

    private fun resolveInside(root: File, relativePath: String): File? {
        if (relativePath.isBlank() || relativePath.startsWith('/') ||
            relativePath.contains('\\') || relativePath.contains('\u0000')
        ) return null
        val parts = relativePath.split('/')
        if (parts.any { it.isBlank() || it == "." || it == ".." }) return null
        val output = File(root, relativePath)
        val canonical = try { output.canonicalFile } catch (_: Exception) { return null }
        if (!canonical.path.startsWith(root.path + File.separator)) return null
        var current = root
        for (part in parts) {
            current = File(current, part)
            if (java.nio.file.Files.isSymbolicLink(current.toPath())) return null
        }
        return output
    }

    private fun ensureRoot() {
        if (!projectsDirectory.exists() && !projectsDirectory.mkdirs()) {
            throw IOException("Cannot create projects directory")
        }
        if (!projectsDirectory.isDirectory || java.nio.file.Files.isSymbolicLink(projectsDirectory.toPath())) {
            throw IOException("Projects path is not a safe directory")
        }
    }

    companion object {
        private val PROJECT_NAME_PATTERN = Regex("^[A-Za-z][A-Za-z0-9_-]{0,39}$")

        fun isValidProjectName(name: String): Boolean =
            PROJECT_NAME_PATTERN.matches(name) && name != "." && name != ".."
    }
}
