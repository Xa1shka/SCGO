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
)

object DiaryCatalog {
    val all: List<Diary> = listOf(
        Diary("sgo", "Сетевой Город. Образование", "Электронный дневник в большинстве регионов России", DiaryStatus.READY, tab = 1),
        Diary("mosh", "Моя школа (school.mos.ru)", "Московская электронная школа", DiaryStatus.BETA, "https://school.mos.ru", 0),
        Diary("fgis", "ФГИС «Моя школа»", "Федеральный портал myschool.edu.ru", DiaryStatus.SOON, "https://myschool.edu.ru"),
        Diary("eljur", "ЭлЖур", "Электронный журнал eljur.ru", DiaryStatus.SOON, "https://eljur.ru"),
        Diary("dnevnik", "Дневник.ру", "Электронный дневник dnevnik.ru", DiaryStatus.SOON, "https://dnevnik.ru"),
    )
}
