package ru.taurlom.tnote.domain.model

/**
 * Темы оформления приложения. Выбор хранится в настройках (DataStore) и в
 * манифесте резервной копии по [name] — поэтому enum живёт в domain.
 * Подпись для UI (строковый ресурс) — extension `labelRes` в
 * presentation/theme/ThemeKind.kt; маппинг цветов — presentation/theme/Themes.kt.
 */
enum class ThemeKind {
    SYSTEM,
    DARK,
    LIGHT,
    OCEAN,
    FOREST,
    AUTUMN,
    ATLAS,
    ;

    companion object {
        fun fromName(name: String): ThemeKind {
            // Имя из предыдущей версии темы и её резервных копий.
            val canonicalName = if (name == "ANTIQUE_ATLAS") ATLAS.name else name
            return entries.find { it.name == canonicalName } ?: SYSTEM
        }
    }
}
