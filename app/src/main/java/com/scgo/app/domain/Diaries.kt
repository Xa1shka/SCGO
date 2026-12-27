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

    /** Дневники с реальной интеграцией и экраном входа (пункты 1–4 меню). */
    fun main(code: String): List<Diary> = forCountry(code).filter { it.tab != null && it.tab in 0..4 }

    /** Пункт «Другие»: региональные и ещё не подключённые дневники страны. */
    fun others(code: String): List<Diary> = forCountry(code).filter { d -> main(code).none { it.id == d.id } }

    val all: List<Diary> = listOf(
        Diary("sgo", "Сетевой Город. Образование", "Электронный дневник в большинстве регионов России", DiaryStatus.READY, tab = 1, source = Source.NETSCHOOL),
        Diary("mosh", "Моя школа", "Электронный дневник «Моя школа». Работает во всех регионах: вход на официальном сайте", DiaryStatus.READY, "https://myschool.edu.ru", 0, Source.MOSH),
        Diary("eljur", "ЭлЖур", "Электронный журнал eljur.ru: вход по логину и паролю, расписание, домашка и оценки", DiaryStatus.READY, "https://eljur.ru", 3, Source.ELJUR),
        Diary("dnevnik", "Дневник.ру", "Электронный дневник dnevnik.ru: вход на официальной странице по логину и паролю или через Госуслуги, расписание, домашка и оценки", DiaryStatus.READY, "https://dnevnik.ru", 4, Source.DNEVNIK),

        // Экспериментальная, но подключённая интеграция портала Московской области.
        Diary("mosreg", "Школьный портал Московской области", "Вход через портал и загрузка расписания, домашки и оценок", DiaryStatus.BETA, "https://school.mosreg.ru", 6, Source.MOSREG),

        // ---- Каталог платформ без интеграции: не показываем их как подключаемые до появления API-клиента. ----
        Diary("spb", "Петербургское образование", "Электронная школа Санкт-Петербурга: поддержка загрузки данных ещё готовится", DiaryStatus.SOON, "https://petersburgedu.ru"),
        Diary("tatar", "Электронное образование Татарстана", "Региональный дневник Республики Татарстан: интеграция готовится", DiaryStatus.SOON, "https://edu.tatar.ru"),
        Diary("bash", "Электронная школа Башкортостана", "Региональный дневник Республики Башкортостан: интеграция готовится", DiaryStatus.SOON, "https://edu.bashkortostan.ru"),
        Diary("chuv", "Электронное образование Чувашии", "Региональный дневник Чувашской Республики: интеграция готовится", DiaryStatus.SOON, "https://edu.cap.ru"),
        Diary("perm", "Пермские электронные дневники", "Региональная система Пермского края: интеграция готовится", DiaryStatus.SOON),
        Diary("kontur", "Контур.Школа", "Электронный дневник и журнал: интеграция готовится", DiaryStatus.SOON, "https://kontur.school"),
        Diary("elschool", "ЭлШкул (Elschool)", "Электронный дневник Elschool: интеграция готовится", DiaryStatus.SOON, "https://elschool.ru"),

        Diary("by-schools", "Schools.by", "Электронный дневник Беларуси: интеграция готовится", DiaryStatus.SOON, "https://schools.by", country = "BY"),
        Diary("by-znay", "Знай·бай", "Электронный дневник и журнал Беларуси: интеграция готовится", DiaryStatus.SOON, country = "BY"),

        Diary("kz-kundelik", "Kundelik.kz", "Электронный дневник Казахстана: интеграция готовится", DiaryStatus.SOON, "https://kundelik.kz", country = "KZ"),
        Diary("kz-mektep", "Mektep", "Региональный электронный журнал: интеграция готовится", DiaryStatus.SOON, "https://mektep.edu.kz", country = "KZ"),
        Diary("kz-bilimal", "Bilimal", "Региональный электронный журнал: интеграция готовится", DiaryStatus.SOON, "https://bilimal.kz", country = "KZ"),

        Diary("ua-edina", "Єдина школа", "Электронный журнал и дневник: интеграция готовится", DiaryStatus.SOON, country = "UA"),
    )
}
