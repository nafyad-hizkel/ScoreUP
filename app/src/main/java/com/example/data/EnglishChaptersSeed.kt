package com.example.data

/**
 * Verified Grade 10 English textbook contents extracted strictly from
 * "English for Ethiopia, Student Textbook, Grade 10" (August 2023),
 * Contents pages iv, v, and vi (with unit end pages confirmed from the
 * printed unit boundaries).
 *
 * Only chapter metadata is stored here—never notes, explanations, or questions.
 * No chapters are seeded for any other subject.
 */
object EnglishChaptersSeed {

    const val ENGLISH_SUBJECT_ID = "english"

    val chapters: List<Chapter> = listOf(
        Chapter(
            id = "ch_01",
            number = 1L,
            title = "Population Growth",
            firstPage = 1L,
            lastPage = 36L,
            topics = listOf(
                "1.1 Listening: Population Explosion",
                "1.2 Speaking",
                "1.3 Reading: Population Growth",
                "1.4 Grammar",
                "1.5 Writing"
            )
        ),
        Chapter(
            id = "ch_02",
            number = 2L,
            title = "Travel Behaviors",
            firstPage = 37L,
            lastPage = 64L,
            topics = listOf(
                "2.1 Listening: Travelling and Places",
                "2.2 Speaking",
                "2.3 Reading: Travel Behaviors",
                "2.4 Grammar",
                "2.5 Writing"
            )
        ),
        Chapter(
            id = "ch_03",
            number = 3L,
            title = "Punctuality",
            firstPage = 65L,
            lastPage = 91L,
            topics = listOf(
                "3.1 Listening: Punctual Students",
                "3.2 Speaking",
                "3.3 Reading: Punctuality",
                "3.4 Vocabulary",
                "3.5 Grammar",
                "3.6 Writing"
            )
        ),
        Chapter(
            id = "ch_04",
            number = 4L,
            title = "Tourist Attractions",
            firstPage = 92L,
            lastPage = 118L,
            topics = listOf(
                "4.1 Listening: Giving Information for Tourists",
                "4.2 Speaking",
                "4.3 Reading: Tourism",
                "4.4 Vocabulary",
                "4.5 Grammar",
                "4.6 Writing"
            )
        ),
        Chapter(
            id = "ch_05",
            number = 5L,
            title = "Honey Processing",
            firstPage = 119L,
            lastPage = 143L,
            topics = listOf(
                "5.1 Listening: Honey Processing",
                "5.2 Speaking",
                "5.3 Reading: The Importance of Honey",
                "5.4 Vocabulary",
                "5.5 Grammar",
                "5.6 Writing"
            )
        ),
        Chapter(
            id = "ch_06",
            number = 6L,
            title = "Migration",
            firstPage = 144L,
            lastPage = 174L,
            topics = listOf(
                // Subtitle is blank on Contents page v; kept empty intentionally.
                "6.1 Listening:",
                "6.2 Speaking",
                "6.3 Reading: Migration in Ethiopia",
                "6.4 Vocabulary",
                "6.5 Grammar: Tense",
                "6.6 Writing"
            )
        ),
        Chapter(
            id = "ch_07",
            number = 7L,
            title = "Branding Ethiopia and National Identity",
            firstPage = 175L,
            lastPage = 216L,
            topics = listOf(
                "7.1 Listening",
                "7.2 Speaking",
                "7.3 Reading",
                "7.4 Vocabulary",
                "7.5 Grammar",
                "7.6 Writing"
            )
        ),
        Chapter(
            id = "ch_08",
            number = 8L,
            title = "The Healing Power of Plants",
            firstPage = 217L,
            lastPage = 242L,
            topics = listOf(
                "8.1 Listening",
                "8.2 Speaking",
                // Exact spelling printed on Contents page v and heading p.227.
                "8.3 Reading: A Traditional Medicine, Moringa Olifera",
                "8.4 Vocabulary",
                "8.5 Grammar",
                "8.6 Writing"
            )
        ),
        Chapter(
            id = "ch_09",
            number = 9L,
            title = "Multilingualism",
            firstPage = 243L,
            lastPage = 272L,
            topics = listOf(
                "9.1 Listening: Multilingualism",
                "9.2 Speaking",
                "9.3 Reading : Cognitive Benefits of being Multilingual",
                // Order preserved as printed on Contents page vi (Writing precedes Grammar & Vocabulary).
                "9.4 Writing: Letters Writing",
                "9.5 Grammar",
                "9.6 Vocabulary"
            )
        ),
        Chapter(
            id = "ch_10",
            number = 10L,
            title = "Digital Vs Satellite Television",
            firstPage = 273L,
            lastPage = 316L,
            topics = listOf(
                "10.1 Listening",
                "10.2 Speaking",
                "10.3 Reading",
                "10.4 Vocabulary",
                "10.5 Grammar",
                "10.6 Writing"
            )
        )
    )

    fun displayLabel(chapter: Chapter): String = "Unit ${chapter.number}: ${chapter.title}"
}
