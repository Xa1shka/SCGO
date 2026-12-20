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
)

/**
 * В приложении одна встроенная модель: InternVL3.5 1B (формат LiteRT-LM).
 * Лицензия Apache-2.0, скачивается с Hugging Face без регистрации и токена.
 */
object AiCatalog {
    val model = AiModel(
        id = "internvl35-1b",
        title = "InternVL 3.5 · 1B",
        tagline = "Текст и фото заданий · быстрая",
        about = "Одна лёгкая модель на всё: отвечает на вопросы, объясняет темы и разбирает задания по фото. " +
            "Скачивается без регистрации, дальше работает без интернета.",
        sizeBytes = 820_000_000L,
        url = "https://huggingface.co/litert-community/InternVL3_5-1B/resolve/main/model.litertlm",
        fileName = "InternVL3_5-1B.litertlm",
        vision = true,
        pageUrl = "https://huggingface.co/litert-community/InternVL3_5-1B",
    )
}
