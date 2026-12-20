package com.scgo.app.ai

/** Модель, которую можно поставить на телефон. */
data class AiModel(
    val id: String,
    val title: String,
    val tagline: String,
    val about: String,
    val sizeBytes: Long,
    val url: String,
    val fileName: String,
    /** Понимает фотографии (можно присылать задания). */
    val vision: Boolean,
    /** Для скачивания нужен токен Hugging Face и принятая лицензия. */
    val gated: Boolean,
    /** Контекст модели (токены на запрос + ответ). */
    val maxTokens: Int,
    val pageUrl: String? = null,
)

object AiCatalog {
    const val CUSTOM_ID = "custom"

    val builtin: List<AiModel> = listOf(
        AiModel(
            id = "gemma3n-e2b",
            title = "Gemma 3n E2B",
            tagline = "Текст + фото заданий",
            about = "Лучший выбор: понимает фотографии, хорошо объясняет решения по шагам. Нужен телефон с 6+ ГБ памяти.",
            sizeBytes = 3_136_226_711L,
            url = "https://huggingface.co/google/gemma-3n-E2B-it-litert-preview/resolve/main/gemma-3n-E2B-it-int4.task",
            fileName = "gemma-3n-E2B-it-int4.task",
            vision = true, gated = true, maxTokens = 4096,
            pageUrl = "https://huggingface.co/google/gemma-3n-E2B-it-litert-preview",
        ),
        AiModel(
            id = "qwen25-15b",
            title = "Qwen 2.5 · 1.5B",
            tagline = "Только текст · лёгкая",
            about = "Быстрая и компактная, скачивается без регистрации. Фото не понимает, но отвечает на вопросы и объясняет темы.",
            sizeBytes = 1_600_000_000L,
            url = "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv1280.task",
            fileName = "Qwen2.5-1.5B-Instruct_q8_ekv1280.task",
            vision = false, gated = false, maxTokens = 1280,
            pageUrl = "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct",
        ),
    )
}
