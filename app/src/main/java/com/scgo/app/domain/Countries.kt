package com.scgo.app.domain

data class Country(val code: String, val name: String)

/** Страны, для которых есть каталог дневников. Пока только Российская Федерация. */
object Countries {
    val all: List<Country> = listOf(Country("RU", "Российская Федерация"))
    val default: Country = all.first()
}
