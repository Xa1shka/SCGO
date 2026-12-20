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
 * В приложении одна встроенная модель: Qwen3 1.7B (формат LiteRT-LM, int8).
 * Хорошо понимает русский, лицензия Apache-2.0, скачивается с Hugging Face без регистрации и токена.
 * Версия int8 выбрана потому, что по умолчанию приложение считает на процессоре (CPU), а там она быстрее int4.
 */
object AiCatalog {
    val model = AiModel(
        id = "qwen3-1.7b",
        title = "Qwen3 · 1.7B",
        tagline = "Хороший русский · только текст",
        about = "Умная лёгкая модель: нормально понимает русский, объясняет темы, решает задачи по шагам и проверяет решения. " +
            "Скачивается без регистрации, дальше работает без интернета.",
        sizeBytes = 1_755_000_000L,
        url = "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3_1.7B.litertlm",
        fileName = "Qwen3_1.7B.litertlm",
        vision = false,
        pageUrl = "https://huggingface.co/litert-community/Qwen3-1.7B",
    )
}
