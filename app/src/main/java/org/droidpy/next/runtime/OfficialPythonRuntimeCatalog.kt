package org.droidpy.next.runtime

/**
 * Pinned official Android CPython releases mirrored from Frostwork's toolchain locks.
 *
 * This catalog is metadata only: it does not download, extract, launch, or certify a
 * runtime. SOABI must still be probed from the exact interpreter after installation.
 */
object OfficialPythonRuntimeCatalog {
    enum class Channel {
        PRIMARY,
        SECONDARY
    }

    /**
     * Frostwork's native-wheel build target is intentionally distinct from the
     * official CPython runtime's Android minimum API (24).
     */
    data class BuildTarget(
        val minimumWheelApi: Int,
        val wheelPlatformTag: String,
        val rustTarget: String,
        val ndkRevision: String
    )

    data class Release(
        val version: String,
        val archiveFileName: String,
        val downloadUrl: String,
        val sha256: String,
        val libpython: String,
        val channel: Channel
    )

    private val buildTarget = BuildTarget(
        minimumWheelApi = 29,
        wheelPlatformTag = "android_29_arm64_v8a",
        rustTarget = "aarch64-linux-android",
        ndkRevision = "30.0.16248370"
    )

    private val releases = listOf(
        Release(
            version = "3.14.11",
            archiveFileName = "python-3.14.11-aarch64-linux-android.tar.gz",
            downloadUrl = "https://www.python.org/ftp/python/3.14.11/python-3.14.11-aarch64-linux-android.tar.gz",
            sha256 = "7d4ee7897a964d7045a4f0938d19491583a5e747165d69ad25dfa038189e8ab4",
            libpython = "libpython3.14.so",
            channel = Channel.PRIMARY
        ),
        Release(
            version = "3.15.3",
            archiveFileName = "python-3.15.3-aarch64-linux-android.tar.gz",
            downloadUrl = "https://www.python.org/ftp/python/3.15.3/python-3.15.3-aarch64-linux-android.tar.gz",
            sha256 = "d15c5fd798d5e159754a75ac7a20af3915a6204f2afa49fbc82b49eb367dbdeb",
            libpython = "libpython3.15.so",
            channel = Channel.SECONDARY
        )
    )

    /** Ordered with the default runtime first. */
    fun available(): List<Release> = releases.toList()

    fun primary(): Release = releases.single { it.channel == Channel.PRIMARY }

    fun find(version: String): Release? = releases.singleOrNull { it.version == version }

    fun buildTarget(): BuildTarget = buildTarget.copy()
}
