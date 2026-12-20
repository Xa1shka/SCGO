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
 * В приложении одна встроенная модель: InternVL3 2B (формат LiteRT-LM): текст и фото в одном файле, около 1,4 ГБ.
 * Зрение: InternViT-300M, язык: Qwen2.5-1.5B. Лицензия Apache-2.0, скачивается с Hugging Face без регистрации и токена.
 */
object AiCatalog {
    val model = AiModel(
        id = "internvl3-2b",
        title = "InternVL3 · 2B",
        tagline = "Текст и фото заданий · одна модель",
        about = "Одна модель на всё: отвечает на вопросы, объясняет темы, решает задачи по шагам и разбирает задания по фото. " +
            "Скачивается без регистрации, дальше работает без интернета.",
        sizeBytes = 1_430_000_000L,
        url = "https://huggingface.co/litert-community/InternVL3-2B/resolve/main/InternVL3-2B.litertlm",
        fileName = "InternVL3-2B.litertlm",
        vision = true,
        pageUrl = "https://huggingface.co/litert-community/InternVL3-2B",
    )
}
