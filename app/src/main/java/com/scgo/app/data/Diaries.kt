package com.scgo.app.domain

enum class DiaryStatus(val label: String) {
    READY("Доступно"), BETA("Экспериментально"), SOON("Скоро")
}

/** [tab] — номер вкладки на экране подключения, если дневник уже поддерживается. */
data class Diary(
    val id: String,
    val name: String,
    val desc: String,
    val status: DiaryStatus,
    val site: String = "",
    val tab: Int? = null,
    /** Источник расписания, который включается при подключении этого дневника. */
    val source: Source? = null,
    /** Код страны (ISO), для которой дневник доступен. */
    val country: String = "RU",
)

object DiaryCatalog {
    fun forCountry(code: String): List<Diary> = all.filter { it.country == code }
    fun byId(id: String?): Diary? = all.firstOrNull { it.id == id }

    /** Основные дневники страны, вход в которые работает (пункты 1–4 меню). */
    fun main(code: String): List<Diary> = forCountry(code).filter { it.tab != null && it.tab in 0..4 }

    /** Пункт «Другие»: региональные и ещё не подключённые дневники страны. */
    fun others(code: String): List<Diary> = forCountry(code).filter { d -> main(code).none { it.id == d.id } }

    val all: List<Diary> = listOf(
        Diary("sgo", "Сетевой Город. Образование", "Электронный дневник в большинстве регионов России", DiaryStatus.READY, tab = 1, source = Source.NETSCHOOL),
        Diary("mosh", "Моя школа", "Электронный дневник «Моя школа». Работает во всех регионах: вход на официальном сайте", DiaryStatus.READY, "https://myschool.edu.ru", 0, Source.MOSH),
        Diary("eljur", "ЭлЖур", "Электронный журнал eljur.ru: вход по логину и паролю, расписание, домашка и оценки", DiaryStatus.READY, "https://eljur.ru", 3, Source.ELJUR),
        Diary("dnevnik", "Дневник.ру", "Электронный дневник dnevnik.ru: вход на официальной странице по логину и паролю или через Госуслуги, расписание, домашка и оценки", DiaryStatus.READY, "https://dnevnik.ru", 4, Source.DNEVNIK),

        // ---- Экспериментальные: региональные и зарубежные дневники. Подключение пока в разработке. ----
        Diary("mosreg", "Школьный портал Московской области", "Вход по логину и паролю или через Госуслуги (ЕСИА): расписание, домашка и оценки", DiaryStatus.BETA, "https://school.mosreg.ru", 6, Source.MOSREG),
        Diary("spb", "Петербургское образование", "Электронная школа Санкт-Петербурга: расписание, оценки и домашка", DiaryStatus.BETA, "https://petersburgedu.ru"),
        Diary("tatar", "Электронное образование Татарстана", "Региональный дневник Республики Татарстан", DiaryStatus.BETA, "https://edu.tatar.ru"),
        Diary("bash", "Электронная школа Башкортостана", "Региональный дневник Республики Башкортостан", DiaryStatus.BETA, "https://edu.bashkortostan.ru"),
        Diary("chuv", "Электронное образование Чувашии", "Региональный дневник Чувашской Республики", DiaryStatus.BETA, "https://edu.cap.ru"),
        Diary("perm", "Пермские электронные дневники", "Региональная система Пермского края", DiaryStatus.BETA),
        Diary("kontur", "Контур.Школа", "Электронный дневник и журнал Контур.Школа: расписание, оценки и домашка", DiaryStatus.BETA, "https://kontur.school"),
        Diary("elschool", "ЭлШкул (Elschool)", "Электронный дневник Elschool: расписание, оценки и домашка", DiaryStatus.BETA, "https://elschool.ru"),

        Diary("by-schools", "Schools.by", "Самый распространённый электронный дневник Беларуси", DiaryStatus.BETA, "https://schools.by", country = "BY"),
        Diary("by-znay", "Знай·бай", "Электронный дневник и журнал для школ Беларуси", DiaryStatus.BETA, country = "BY"),

        Diary("kz-kundelik", "Kundelik.kz", "Электронный дневник Казахстана: расписание, оценки и домашка", DiaryStatus.BETA, "https://kundelik.kz", country = "KZ"),
        Diary("kz-mektep", "Mektep", "Региональный электронный журнал Мангистауской области (mektep.edu.kz)", DiaryStatus.BETA, "https://mektep.edu.kz", country = "KZ"),
        Diary("kz-bilimal", "Bilimal", "Региональный электронный журнал Карагандинской области (bilimal.kz)", DiaryStatus.BETA, "https://bilimal.kz", country = "KZ"),

        Diary("ua-edina", "Єдина школа", "Электронный журнал и дневник для украинских школ", DiaryStatus.BETA, country = "UA"),
    )
}
