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
)

object DiaryCatalog {
    val all: List<Diary> = listOf(
        Diary("sgo", "Сетевой Город. Образование", "Электронный дневник в большинстве регионов России", DiaryStatus.READY, tab = 1, source = Source.NETSCHOOL),
        Diary("mosh", "Моя школа", "Электронный дневник «Моя школа». Сейчас вход работает через school.mos.ru (Москва); остальные регионы — в разработке", DiaryStatus.BETA, "https://myschool.edu.ru", 0, Source.MOSH),
        Diary("eljur", "ЭлЖур", "Электронный журнал eljur.ru: вход по логину и паролю, расписание, домашка и оценки", DiaryStatus.BETA, "https://eljur.ru", 3, Source.ELJUR),
        Diary("dnevnik", "Дневник.ру", "Электронный дневник dnevnik.ru: вход через официальную страницу (в т. ч. Госуслуги), расписание, домашка и оценки", DiaryStatus.BETA, "https://dnevnik.ru", 4, Source.DNEVNIK),
    )
}
