package org.droidpy.next

import androidx.compose.ui.graphics.Color

/**
 * Extensible appearance catalogs. Add a preset here; UI screens consume semantic
 * tokens from the selected definition instead of embedding per-screen colors.
 */
data class SyntaxPalette(
    val keyword: Color,
    val string: Color,
    val number: Color,
    val comment: Color,
    val builtin: Color,
    val function: Color,
    val boolean: Color,
    val operator: Color
)

data class ThemePreset(
    val name: String,
    val label: String,
    val primary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val onBackground: Color,
    val onSurface: Color,
    val light: Boolean = false,
    val surfaceVariant: Color = surface,
    val onSurfaceVariant: Color = onSurface,
    val outline: Color = surface
) {
    /**
     * Syntax colors remain distinct from workspace UI colors. The active theme
     * supplies only the keyword accent; each token class keeps its own role.
     */
    val syntax: SyntaxPalette get() = syntaxFor(light)

    /** Syntax token colors follow the actual glass-composited workspace brightness. */
    fun syntaxFor(lightSurface: Boolean): SyntaxPalette =
        if (lightSurface) SyntaxPalette(
            keyword = primary,
            string = Color(0xFF9A4B00),
            number = Color(0xFF174EA6),
            comment = Color(0xFF64748B),
            builtin = Color(0xFF087567),
            function = Color(0xFF006B9A),
            boolean = Color(0xFFB4234D),
            operator = Color(0xFF475569)
        ) else SyntaxPalette(
            keyword = primary,
            string = Color(0xFFFFD166),
            number = Color(0xFFA8CCFF),
            comment = Color(0xFFB0B9CC),
            builtin = Color(0xFF75E7D5),
            function = Color(0xFF79D4FF),
            boolean = Color(0xFFFF91A9),
            operator = Color(0xFFD0D8EF)
        )
    companion object {
        val entries: List<ThemePreset> = listOf(
            ThemePreset("ROSE", "櫻花蜜桃", Color(0xFFB94F78, surfaceVariant = Color(0xFFF6E5EC), onSurfaceVariant = Color(0xFF795C68), outline = Color(0xFFD7B9C5)), Color(0xFFE6A0B7), Color(0xFFFFF7FA), Color(0xFFFFFBFC), Color(0xFF35212A), Color(0xFF35212A), true),
            ThemePreset("LAVENDER", "薰衣草紫", Color(0xFF7656A5, surfaceVariant = Color(0xFFECE5F5), onSurfaceVariant = Color(0xFF665B76), outline = Color(0xFFC9BDD9)), Color(0xFFB39AD8), Color(0xFFFAF7FF), Color(0xFFFFFBFF), Color(0xFF292235), Color(0xFF292235), true),
            ThemePreset("MILKTEA", "焦糖奶茶", Color(0xFF8B6047, surfaceVariant = Color(0xFFF0E5DC), onSurfaceVariant = Color(0xFF746055), outline = Color(0xFFD1BFB2)), Color(0xFFC69A79), Color(0xFFFAF6F2), Color(0xFFFFFBF7), Color(0xFF33251E), Color(0xFF33251E), true),
            ThemePreset("MATCHA", "抹茶生乳", Color(0xFF557A45, surfaceVariant = Color(0xFFE7EEDF), onSurfaceVariant = Color(0xFF5E6C57), outline = Color(0xFFC1CCB8)), Color(0xFF9BB783), Color(0xFFF7FAF3), Color(0xFFFCFFF8), Color(0xFF263022), Color(0xFF263022), true),
            ThemePreset("SKY", "海鹽蘇打", Color(0xFF287A9B, surfaceVariant = Color(0xFFE0EFF5), onSurfaceVariant = Color(0xFF526B76), outline = Color(0xFFB6CDD7)), Color(0xFF80BBD0), Color(0xFFF3FAFD), Color(0xFFFAFDFF), Color(0xFF1C2C34), Color(0xFF1C2C34), true),
            ThemePreset("BERRY", "絲絨莓果", Color(0xFFD18BB5, surfaceVariant = Color(0xFF38283F), onSurfaceVariant = Color(0xFFD0B9D2), outline = Color(0xFF65516C)), Color(0xFF9C78C5), Color(0xFF19121F), Color(0xFF241A2B), Color(0xFFF6EAF5), Color(0xFFF6EAF5)),
            ThemePreset("ROSEGOLD", "黑曜玫金", Color(0xFFC18A83, surfaceVariant = Color(0xFF34282B), onSurfaceVariant = Color(0xFFD0B9BA), outline = Color(0xFF665254)), Color(0xFFB78C70), Color(0xFF171416), Color(0xFF211B1D), Color(0xFFF5E9E9), Color(0xFFF5E9E9)),
            ThemePreset("STARRY", "星夜紫夢", Color(0xFF9B8BE8, surfaceVariant = Color(0xFF292F46), onSurfaceVariant = Color(0xFFB9C0DC), outline = Color(0xFF515A78)), Color(0xFF6CA9D9), Color(0xFF101321), Color(0xFF191E30), Color(0xFFE9ECFA), Color(0xFFE9ECFA)),
            ThemePreset("DARK", "極夜深灰", Color(0xFF10B981, surfaceVariant = Color(0xFF1A2232), onSurfaceVariant = Color(0xFFB6C0CF), outline = Color(0xFF3B465A)), Color(0xFFF59E0B), Color(0xFF0B0F17), Color(0xFF121826), Color(0xFFE9EEF6), Color(0xFFE9EEF6)),
            ThemePreset("LIGHT", "晨光純白", Color(0xFF087F5B, surfaceVariant = Color(0xFFE9EEF5), onSurfaceVariant = Color(0xFF465366), outline = Color(0xFF8793A5)), Color(0xFF9A5B00), Color(0xFFF7F9FC), Color(0xFFFFFFFF), Color(0xFF17202D), Color(0xFF17202D), true),
            ThemePreset("PEONY", "胭脂牡丹", Color(0xFF9C426D, surfaceVariant = Color(0xFFF3E2EA), onSurfaceVariant = Color(0xFF765667), outline = Color(0xFFD5B6C5)), Color(0xFFD98BAE), Color(0xFFFFF6FA), Color(0xFFFFFBFD), Color(0xFF321D29), Color(0xFF321D29), true),
            ThemePreset("CHAMPAGNE", "香檳珍珠", Color(0xFF8A6635, surfaceVariant = Color(0xFFF0E9DB), onSurfaceVariant = Color(0xFF706553), outline = Color(0xFFD0C4AD)), Color(0xFFC6A36B), Color(0xFFFAF7F0), Color(0xFFFFFCF6), Color(0xFF30291E), Color(0xFF30291E), true),
            ThemePreset("MOONROSE", "月影薔薇", Color(0xFFD18BA6, surfaceVariant = Color(0xFF352A3A), onSurfaceVariant = Color(0xFFD0BAC8), outline = Color(0xFF665363)), Color(0xFF9C7898), Color(0xFF17131A), Color(0xFF211B25), Color(0xFFF5EAF1), Color(0xFFF5EAF1)),
            ThemePreset("AURORAPINK", "極光粉霧", Color(0xFFD875A8, surfaceVariant = Color(0xFF3B2B43), onSurfaceVariant = Color(0xFFD5BED0), outline = Color(0xFF6B5369)), Color(0xFF9A83C9), Color(0xFF1B1420), Color(0xFF251C2C), Color(0xFFF8EAF4), Color(0xFFF8EAF4))
        )
        val DARK: ThemePreset get() = entries.first { it.name == "DARK" }
    }
}

data class ScenePreset(val name: String, val label: String, val rendererIndex: Int, val colors: List<Color>) {
    companion object {
        val entries: List<ScenePreset> = listOf(
            ScenePreset("AUTO", "自動", 0, listOf(Color(0xFF343E72), Color(0xFFF2B8CC), Color(0xFF496E86), Color(0xFFE7AFC8))),
            ScenePreset("SPRING", "春", 1, listOf(Color(0xFF343E72), Color(0xFFF2B8CC), Color(0xFF496E86), Color(0xFFE7AFC8))),
            ScenePreset("SUMMER", "夏", 2, listOf(Color(0xFF17628A), Color(0xFF9BD8E7), Color(0xFF267D86), Color(0xFFFFE29A))),
            ScenePreset("AUTUMN", "秋", 3, listOf(Color(0xFF4B3458), Color(0xFFE6A16B), Color(0xFF65475A), Color(0xFFE0A05D))),
            ScenePreset("WINTER", "冬", 4, listOf(Color(0xFF172C50), Color(0xFFAABBD0), Color(0xFF344D6A), Color(0xFFDDEBFA)))
        )
        // Stable named accessors keep existing renderer/UI references working
        // while the catalog itself remains data-driven and easy to extend.
        val AUTO: ScenePreset get() = entries.first { it.name == "AUTO" }
        val SPRING: ScenePreset get() = entries.first { it.name == "SPRING" }
        val SUMMER: ScenePreset get() = entries.first { it.name == "SUMMER" }
        val AUTUMN: ScenePreset get() = entries.first { it.name == "AUTUMN" }
        val WINTER: ScenePreset get() = entries.first { it.name == "WINTER" }
    }
}
