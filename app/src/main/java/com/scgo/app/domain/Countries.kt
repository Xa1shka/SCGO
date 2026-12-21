package com.scgo.app.domain

/** [available] — для страны уже есть каталог дневников; иначе показывается «Скоро…». */
data class Country(val code: String, val name: String, val available: Boolean)

/** Страны каталога дневников. Подключение работает только для РФ; для остальных — экспериментальный список. */
object Countries {
    val all: List<Country> = listOf(
        Country("RU", "Российская Федерация", true),
        Country("UA", "Украина", false),
        Country("BY", "Беларусь", false),
        Country("KZ", "Казахстан", false),
    )
    val default: Country = all.first()

    /** Язык интерфейса, соответствующий стране; для РФ — русский. */
    fun languageOf(c: Country): AppLanguage = AppLanguage.entries.firstOrNull { it.code == c.code } ?: AppLanguage.RU
    fun byCode(code: String): Country = all.firstOrNull { it.code == code } ?: default
}

/** Языки интерфейса. Пока доступен только русский; остальные — «Скоро». */
enum class AppLanguage(val code: String, val nativeName: String, val available: Boolean) {
    RU("RU", "Русский", true),
    UA("UA", "Українська", false),
    BY("BY", "Беларуская", false),
    KZ("KZ", "Қазақша", false);

    companion object {
        fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code && it.available } ?: RU
    }
}
