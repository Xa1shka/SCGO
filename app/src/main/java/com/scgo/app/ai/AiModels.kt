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
 * Три модели, все до 2 ГБ, Apache-2.0, скачиваются с Hugging Face без регистрации и токена (формат LiteRT-LM).
 */
object AiCatalog {
    val internvl = AiModel(
        id = "internvl3-2b",
        title = "InternVL3 · 2B",
        tagline = "Фото и текст · быстрая",
        about = "Универсальная модель: отвечает на вопросы, объясняет темы, решает задачи по шагам и разбирает задания по фото. " +
            "Самая лёгкая из трёх.",
        sizeBytes = 1_430_000_000L,
        url = "https://huggingface.co/litert-community/InternVL3-2B/resolve/main/InternVL3-2B.litertlm",
        fileName = "InternVL3-2B.litertlm",
        vision = true,
        pageUrl = "https://huggingface.co/litert-community/InternVL3-2B",
    )

    val qwen2vl = AiModel(
        id = "qwen2-vl-2b",
        title = "Qwen2-VL · 2B",
        tagline = "Фото и текст · читает текст с фото",
        about = "Отлично читает текст на фотографиях (учебник, тетрадь, документ), описывает картинки и считает предметы. " +
            "Память в два раза больше, чем у InternVL: дольше помнит разговор. В сложных таблицах может путать строки.",
        sizeBytes = 1_784_000_000L,
        url = "https://huggingface.co/litert-community/Qwen2-VL-2B/resolve/main/Qwen2-VL-2B.litertlm",
        fileName = "Qwen2-VL-2B.litertlm",
        vision = true,
        pageUrl = "https://huggingface.co/litert-community/Qwen2-VL-2B",
    )

    val qwen3 = AiModel(
        id = "qwen3-1.7b",
        title = "Qwen3 · 1.7B",
        tagline = "Только текст · самая умная в словах",
        about = "Лучшая из трёх для текста: хорошо понимает русский, объясняет темы, решает задачи и проверяет решения. " +
            "Фото не понимает.",
        sizeBytes = 1_755_000_000L,
        url = "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3_1.7B.litertlm",
        fileName = "Qwen3_1.7B.litertlm",
        vision = false,
        pageUrl = "https://huggingface.co/litert-community/Qwen3-1.7B",
        noThink = true,
        topK = 20, topP = 0.8, temperature = 0.7,
    )

    val models: List<AiModel> = listOf(internvl, qwen2vl, qwen3)
    val default: AiModel = internvl
}
