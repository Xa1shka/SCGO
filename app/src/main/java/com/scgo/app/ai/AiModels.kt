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
 * Пять моделей, каждая до 3 ГБ, лицензия Apache-2.0, скачиваются с Hugging Face без регистрации и токена (формат LiteRT-LM).
 * Две понимают фото (Gemma 4 E2B и Qwen2-VL), три работают только с текстом.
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

    /** Лучшая в каталоге для фото и текста: понимает изображения, русский язык и длинный контекст (до 32k токенов). */
    val gemma4 = AiModel(
        id = "gemma-4-e2b",
        title = "Gemma 4 · E2B",
        tagline = "Фото и текст · самая сильная",
        about = "Новая модель Google: уверенно разбирает фото заданий, тетрадей, схем и таблиц, хорошо отвечает по-русски " +
            "и держит длинный диалог. Самая требовательная к памяти: нужно около 4 ГБ свободной оперативной памяти, " +
            "на слабых телефонах включайте ускорение GPU или выбирайте модель поменьше.",
        sizeBytes = 2_583_000_000L,
        url = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
        fileName = "gemma-4-E2B-it.litertlm",
        vision = true,
        pageUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm",
        topK = 64, topP = 0.95, temperature = 1.0,
    )

    /** Самая сильная текстовая: 4 млрд параметров, без «рассуждений» — отвечает сразу. */
    val qwen3_4b = AiModel(
        id = "qwen3-4b-instruct-2507",
        title = "Qwen3 · 4B Instruct",
        tagline = "Только текст · самая умная",
        about = "Самая сильная текстовая модель каталога: русский язык, объяснение тем, задачи по математике и физике, " +
            "проверка решений. Отвечает сразу, без длинных рассуждений. Фото не понимает. Контекст небольшой (2048 токенов), " +
            "на GPU занимает около 1,5 ГБ памяти, на процессоре заметно больше.",
        sizeBytes = 2_659_000_000L,
        url = "https://huggingface.co/litert-community/Qwen3-4B-Instruct-2507/resolve/main/qwen3_4b_instruct_2507_mixed_int4.litertlm",
        fileName = "qwen3_4b_instruct_2507_mixed_int4.litertlm",
        vision = false,
        pageUrl = "https://huggingface.co/litert-community/Qwen3-4B-Instruct-2507",
        topK = 20, topP = 0.8, temperature = 0.7,
    )

    /** Золотая середина для текста: умнее Qwen3 1.7B, легче 4B. */
    val qwen35_2b = AiModel(
        id = "qwen3.5-2b",
        title = "Qwen3.5 · 2B",
        tagline = "Только текст · быстрая и точная",
        about = "Новое поколение Qwen: быстрее и точнее Qwen3 1.7B, хорошо считает и объясняет. Золотая середина по скорости " +
            "и качеству, занимает около 2 ГБ. Фото не понимает.",
        sizeBytes = 2_119_843_840L,
        url = "https://huggingface.co/litert-community/Qwen3.5-2B/resolve/main/Qwen3.5-2B_int8.litertlm",
        fileName = "Qwen3.5-2B_int8.litertlm",
        vision = false,
        pageUrl = "https://huggingface.co/litert-community/Qwen3.5-2B",
        noThink = true,
        topK = 20, topP = 0.8, temperature = 0.7,
    )

    val models: List<AiModel> = listOf(gemma4, qwen2vl, qwen35_2b, qwen3_4b, qwen3)
    val default: AiModel = qwen2vl
}
