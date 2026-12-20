package com.scgo.app.ai

/** Модель, которую можно поставить на телефон. */
data class AiModel(
    val id: String,
    val title: String,
    val tagline: String,
    val about: String,
    /** Примерный размер: точный берётся из ответа сервера во время скачивания. */
    val sizeBytes: Long,
    val url: String,
    val fileName: String,
    /** Понимает фотографии (можно присылать задания). */
    val vision: Boolean,
    val pageUrl: String? = null,
    /** Qwen3: добавлять «/no_think», чтобы модель отвечала сразу, без длинных рассуждений. */
    val noThink: Boolean = false,
    val topK: Int = 40,
    val topP: Double = 0.9,
    val temperature: Double = 0.6,
)

/**
 * Три модели, все до 2,5 ГБ, Apache-2.0, скачиваются с Hugging Face без регистрации и токена (формат LiteRT-LM).
 */
object AiCatalog {
    val qwen2vl = AiModel(
        id = "qwen2-vl-2b",
        title = "Qwen2-VL · 2B",
        tagline = "Фото и текст · читает текст с фото",
        about = "Умеет узнавать предметы и продукты на фото (фрукты, еда, вещи), отлично читает текст на фотографиях " +
            "(учебник, тетрадь, документ) и считает предметы. В сложных таблицах может путать строки.",
        sizeBytes = 1_784_000_000L,
        url = "https://huggingface.co/litert-community/Qwen2-VL-2B/resolve/main/Qwen2-VL-2B.litertlm",
        fileName = "Qwen2-VL-2B.litertlm",
        vision = true,
        pageUrl = "https://huggingface.co/litert-community/Qwen2-VL-2B",
    )

    val ovis = AiModel(
        id = "ovis2.5-2b",
        title = "Ovis2.5 · 2B",
        tagline = "Фото и текст · самая умная с фото",
        about = "Самая сильная из моделей с фото: лучше всех узнаёт предметы и продукты, читает текст и диаграммы, " +
            "решает задачи по картинке. Тяжелее остальных, может думать дольше перед ответом.",
        sizeBytes = 2_150_000_000L,
        url = "https://huggingface.co/litert-community/Ovis2.5-2B/resolve/main/Ovis2.5-2B.litertlm",
        fileName = "Ovis2.5-2B.litertlm",
        vision = true,
        pageUrl = "https://huggingface.co/litert-community/Ovis2.5-2B",
        noThink = true,
        topK = 20, topP = 0.8, temperature = 0.7,
    )

    val qwen3 = AiModel(
        id = "qwen3-1.7b",
        title = "Qwen3 · 1.7B",
        tagline = "Только текст · самая умная в словах",
        about = "Лучшая для текста: хорошо понимает русский, объясняет темы, решает задачи и проверяет решения. " +
            "Фото не понимает.",
        sizeBytes = 1_755_000_000L,
        url = "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3_1.7B.litertlm",
        fileName = "Qwen3_1.7B.litertlm",
        vision = false,
        pageUrl = "https://huggingface.co/litert-community/Qwen3-1.7B",
        noThink = true,
        topK = 20, topP = 0.8, temperature = 0.7,
    )

    val models: List<AiModel> = listOf(qwen2vl, ovis, qwen3)
    val default: AiModel = qwen2vl
}
