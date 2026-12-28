package com.scgo.app.data.net

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.scgo.app.domain.FinalMark

/** Причина, по которой отчёт с итоговыми не загрузился: показывается в «Дневнике». */
object NsReport {
    var error by androidx.compose.runtime.mutableStateOf<String?>(null)
}

private fun cells(row: String): List<String> =
    Regex("<t[dh][^>]*>(.*?)</t[dh]>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        .findAll(row).map {
            it.groupValues[1].replace(Regex("<[^>]+>"), " ").replace("&nbsp;", " ")
                .replace(Regex("\\s+"), " ").trim()
        }.toList()

/** Разбор отчёта «Итоговые отметки»: строка с периодами в шапке, ниже — предмет и отметки по порядку. */
fun parseTotalMarks(html: String, year: Int): List<FinalMark> {
    val rows = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        .findAll(html).map { cells(it.groupValues[1]) }.toList()
    val period = Regex("четверт|триместр|полугоди|семестр", RegexOption.IGNORE_CASE)
    val head = rows.indexOfFirst { r -> r.count { period.containsMatchIn(it) } >= 2 }
    if (head < 0) return emptyList()
    val labels = rows[head].drop(rows[head].indexOfFirst { period.containsMatchIn(it) })
    val mark = Regex("^([2-5]|зч|нз|осв)[+-]?$", RegexOption.IGNORE_CASE)
    return rows.drop(head + 1).flatMap { r ->
        val i = r.indexOfFirst { c -> c.count { it.isLetter() } > 2 }
        if (i < 0) emptyList()
        else r.drop(i + 1).zip(labels).filter { mark.matches(it.first) }
            .map { (value, label) -> FinalMark(r[i], label, value, year) }
    }
}
