package com.example

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccentChoice
import com.example.data.AchievementCodes
import com.example.data.AchievementRecord
import com.example.data.AppPreferences
import com.example.data.BookAnnotation
import com.example.data.BookAnnotationGeometry
import com.example.data.BookLinkParser
import com.example.data.BookPageMapper
import com.example.data.EnglishChaptersSeed
import com.example.data.QuizAttempt
import com.example.data.RankingCalculator
import com.example.data.RankingRecord
import com.example.data.SampleContent
import com.example.data.StatusAnalytics
import com.example.data.StudyEvent
import com.example.data.SubjectCatalog
import com.example.data.ThemeMode
import com.example.notifications.StudyReminderScheduler
import com.example.ui.components.subjectSoftColorFor
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.EthiopicFontFamily
import com.example.ui.theme.containsEthiopicScript
import com.example.ui.theme.fontForText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScoreUpUnitTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AppPreferences.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun rankingRules_onlyMixedWithAtLeastTenQuestionsCount() {
        val attempts = listOf(
            // Easy 100% — must NOT count
            QuizAttempt(id = "a1", subjectId = "mathematics", score = 10, totalQuestions = 10, percentage = 100.0, difficulty = "easy"),
            // Mixed 5 questions — must NOT count
            QuizAttempt(id = "a2", subjectId = "mathematics", score = 5, totalQuestions = 5, percentage = 100.0, difficulty = "mixed"),
            // Mixed 10 questions — counts (80%)
            QuizAttempt(id = "a3", subjectId = "mathematics", score = 8, totalQuestions = 10, percentage = 80.0, difficulty = "mixed"),
            // Mixed 10 questions — better attempt in Math (90%)
            QuizAttempt(id = "a4", subjectId = "mathematics", score = 9, totalQuestions = 10, percentage = 90.0, difficulty = "mixed"),
            // Mixed 20 questions — counts (70%) in Physics
            QuizAttempt(id = "a5", subjectId = "physics", score = 14, totalQuestions = 20, percentage = 70.0, difficulty = "mixed")
        )

        val summary = RankingCalculator.computeQualifyingScores(attempts)
        assertEquals(3, summary.qualifyingAttemptCount)
        assertEquals(90.0, summary.subjectBest["mathematics"] ?: -1.0, 0.001)
        assertEquals(70.0, summary.subjectBest["physics"] ?: -1.0, 0.001)
        // Overall average of best qualifying score per subject: (90 + 70) / 2 = 80
        assertEquals(80.0, summary.overallScore ?: -1.0, 0.001)
    }

    @Test
    fun rankingRules_noQualifyingQuizReturnsNullScore() {
        val onlyEasy = listOf(
            QuizAttempt(id = "a1", subjectId = "english", score = 10, totalQuestions = 10, percentage = 100.0, difficulty = "easy")
        )
        val summary = RankingCalculator.computeQualifyingScores(onlyEasy)
        assertNull(summary.overallScore)
        assertEquals(0, summary.qualifyingAttemptCount)
    }

    @Test
    fun rankingPosition_handlesRankingAndTiesCorrectly() {
        val all = listOf(
            RankingRecord(id = "r1", overallScore = 95.0, subjectCount = 2),
            RankingRecord(id = "r2", overallScore = 80.0, subjectCount = 2),
            RankingRecord(id = "me", overallScore = 80.0, subjectCount = 2),
            RankingRecord(id = "r3", overallScore = 60.0, subjectCount = 1)
        )
        val pos = RankingCalculator.computeOverallPosition("me", 80.0, all)
        assertNotNull(pos)
        // Only r1 (95.0) is strictly higher, so tied at 2nd of 4
        assertEquals(2, pos!!.position)
        assertEquals(4, pos.total)
        assertEquals("2nd", pos.ordinalLabel())
    }

    @Test
    fun streakCalculation_allowsOneRestDayPerWeekAndBreaksOnTwo() {
        val today = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 12, 0, 0) // Wednesday
            set(Calendar.MILLISECOND, 0)
        }
        // Active Wed (23), Mon (21) — Tue (22) is 1 rest day -> streak = 2
        val oneRest = setOf("2026-12-23", "2026-12-21")
        val streakOneRest = StatusAnalytics.computeStreak(oneRest, today)
        assertEquals(2, streakOneRest.currentStreakDays)
        assertTrue(streakOneRest.restDayUsedThisWeek)

        // Active Wed (23), Sun (20) — Mon & Tue missed -> streak breaks at 1
        val twoMissed = setOf("2026-12-23", "2026-12-20")
        val streakTwoMissed = StatusAnalytics.computeStreak(twoMissed, today)
        assertEquals(1, streakTwoMissed.currentStreakDays)
    }

    @Test
    fun achievements_earnedBadgesAreNeverRevoked() {
        val summary = StatusAnalytics.computeOverallStatus(
            profile = null,
            subjects = SubjectCatalog.officialSubjects,
            studentSubjects = emptyList(),
            quizAttempts = emptyList(),
            readingSessions = emptyList(),
            revisionItems = emptyList(),
            studyEvents = listOf(
                StudyEvent(id = "ev1", subjectId = "mathematics", type = StudyEvent.TYPE_QUIZ, dateKey = "2026-12-23")
            ),
            persistedAchievements = listOf(
                AchievementRecord(id = AchievementCodes.FIRST_FLASHCARD_SET, code = AchievementCodes.FIRST_FLASHCARD_SET)
            )
        )
        val firstCardBadge = summary.achievements.first { it.code == AchievementCodes.FIRST_FLASHCARD_SET }
        assertTrue(firstCardBadge.earned)
    }

    @Test
    fun appPreferences_persistOfflineAcrossInstances() {
        val prefs1 = AppPreferences(context)
        prefs1.setThemeMode(ThemeMode.DARK)
        prefs1.setAccentChoice(AccentChoice.TEAL)
        prefs1.setTextSizeScale(1.25f)
        prefs1.setHighContrast(true)
        prefs1.setReduceMotion(true)
        prefs1.setTtsSpeed(1.5f)
        prefs1.setQuizTimerEnabled(false)
        prefs1.setDailyGoalMinutes(45)
        prefs1.setTimerLengthMinutes(35)
        prefs1.setReminder(true, 18, 15, setOf(Calendar.MONDAY, Calendar.WEDNESDAY))

        // Simulate fresh app restart
        val prefs2 = AppPreferences(context).state.value
        assertEquals(ThemeMode.DARK, prefs2.themeMode)
        assertEquals(AccentChoice.TEAL, prefs2.accentChoice)
        assertEquals(1.25f, prefs2.textSizeScale, 0.001f)
        assertTrue(prefs2.highContrast)
        assertTrue(prefs2.reduceMotion)
        assertEquals(1.5f, prefs2.ttsSpeed, 0.001f)
        assertFalse(prefs2.quizTimerEnabled)
        assertEquals(45, prefs2.dailyGoalMinutes)
        assertEquals(35, prefs2.timerLengthMinutes)
        assertTrue(prefs2.reminderEnabled)
        assertEquals(18, prefs2.reminderHour)
        assertEquals(15, prefs2.reminderMinute)
        assertEquals(setOf(Calendar.MONDAY, Calendar.WEDNESDAY), prefs2.reminderDays)
    }

    @Test
    fun studyReminderNotification_hidesDetailsOnLockScreen() {
        val notif = StudyReminderScheduler.buildPrivacySafeNotification(context)
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, notif.visibility)
        assertNotNull(notif.publicVersion)
        val publicText = notif.publicVersion?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        assertEquals(context.getString(R.string.reminder_public_lockscreen_text), publicText)
    }

    @Test
    fun ethiopicFontHelper_detectsGeEzScriptCorrectly() {
        assertTrue(containsEthiopicScript("አማርኛ ትምህርት"))
        assertFalse(containsEthiopicScript("Mathematics Grade 10"))
        assertEquals(EthiopicFontFamily, fontForText("ሰላም Grade 10"))
        assertEquals(BodyFontFamily, fontForText("Afaan Oromoo"))
    }

    @Test
    fun subjectSoftColors_providedForAll13Subjects() {
        assertEquals(13, SubjectCatalog.officialSubjects.size)
        for (subject in SubjectCatalog.officialSubjects) {
            val (lightBg, lightIcon) = subjectSoftColorFor(subject.id, isDark = false)
            val (darkBg, darkIcon) = subjectSoftColorFor(subject.id, isDark = true)
            assertTrue(lightBg != lightIcon)
            assertTrue(darkBg != darkIcon)
        }
    }

    @Test
    fun englishChaptersSeed_matchesVerifiedTextbookContents() {
        val chapters = EnglishChaptersSeed.chapters
        assertEquals(10, chapters.size)
        val idPattern = Regex("^[a-zA-Z0-9_\\-]+$")
        chapters.forEachIndexed { idx, ch ->
            val expectedNum = (idx + 1).toLong()
            assertEquals(expectedNum, ch.number)
            assertEquals("ch_%02d".format(expectedNum), ch.id)
            assertTrue(idPattern.matches(ch.id))
            assertTrue(ch.title.isNotBlank() && ch.title.length <= 200)
            assertTrue(ch.firstPage in 1L..2000L)
            assertTrue(ch.lastPage in ch.firstPage..2000L)
            assertTrue(ch.topics.isNotEmpty() && ch.topics.size <= 100)
            assertTrue(ch.topics.first().isNotBlank())
            if (idx == 0) {
                assertEquals(1L, ch.firstPage)
            } else {
                assertEquals(chapters[idx - 1].lastPage + 1L, ch.firstPage)
            }
        }
        assertEquals(316L, chapters.last().lastPage)

        // Exact printed Contents details verified against pp. iv-vi
        val unit6 = chapters[5]
        assertEquals("6.1 Listening:", unit6.topics.first())
        assertFalse(unit6.topics.first().contains("Gulf", ignoreCase = true))

        val unit8 = chapters[7]
        assertTrue(unit8.topics[2].contains("Moringa Olifera"))

        val unit9 = chapters[8]
        val writingIdx = unit9.topics.indexOf("9.4 Writing: Letters Writing")
        val grammarIdx = unit9.topics.indexOf("9.5 Grammar")
        val vocabIdx = unit9.topics.indexOf("9.6 Vocabulary")
        assertTrue(writingIdx >= 0 && grammarIdx > writingIdx && vocabIdx > grammarIdx)

        val unit10 = chapters[9]
        assertEquals("Digital Vs Satellite Television", unit10.title)

        // No sample English content should remain
        assertTrue(SampleContent.forSubject("english").isEmpty())
    }

    @Test
    fun bookLinkParser_validatesUrlsAndNormalizesGoogleDriveLinks() {
        assertTrue(BookLinkParser.isValidHttpUrl("https://example.org/textbooks/g10-english.pdf"))
        assertTrue(BookLinkParser.isValidHttpUrl("http://example.org/book.pdf"))
        assertFalse(BookLinkParser.isValidHttpUrl(""))
        assertFalse(BookLinkParser.isValidHttpUrl("javascript:alert(1)"))
        assertFalse(BookLinkParser.isValidHttpUrl("file:///sdcard/book.pdf"))
        assertFalse(BookLinkParser.isValidHttpUrl("content://media/external/file/1"))
        assertFalse(BookLinkParser.isValidHttpUrl("https://example.org/my book.pdf"))

        val fileId = "1AbCdEfGhIjKlMnOpQrStUvWxYz12345"
        assertEquals(
            fileId,
            BookLinkParser.extractGoogleDriveFileId("https://drive.google.com/file/d/$fileId/view?usp=sharing")
        )
        assertEquals(
            "https://drive.google.com/uc?export=download&id=$fileId",
            BookLinkParser.normalizeDownloadUrl("https://drive.google.com/file/d/$fileId/view?usp=sharing")
        )
        assertEquals(
            fileId,
            BookLinkParser.extractGoogleDriveFileId("https://drive.google.com/open?id=$fileId")
        )
        assertEquals(
            fileId,
            BookLinkParser.extractGoogleDriveFileId("https://drive.usercontent.google.com/download?id=$fileId&export=download")
        )
        val directUrl = "https://cdn.example.org/g10-english.pdf"
        assertNull(BookLinkParser.extractGoogleDriveFileId(directUrl))
        assertEquals(directUrl, BookLinkParser.normalizeDownloadUrl(directUrl))
    }

    @Test
    fun bookLinkParser_checksPdfMagicHeaderAndDriveHtml() {
        val validPdf = "%PDF-1.7\n...".toByteArray(Charsets.US_ASCII)
        val htmlPage = "<!DOCTYPE html><html><body>Not a PDF</body></html>".toByteArray(Charsets.US_ASCII)
        val shortBytes = "%PD".toByteArray(Charsets.US_ASCII)

        assertTrue(BookLinkParser.isPdfMagicHeader(validPdf))
        assertFalse(BookLinkParser.isPdfMagicHeader(htmlPage))
        assertFalse(BookLinkParser.isPdfMagicHeader(shortBytes))

        val accessHtml = "<html><title>Sign in - Google Accounts</title>You need access</html>"
        assertTrue(BookLinkParser.isDriveAccessDeniedPage(accessHtml))
        assertFalse(BookLinkParser.isDriveAccessDeniedPage("<html><body>OK</body></html>"))

        val modernForm = """
            <form id="download-form" action="https://drive.usercontent.google.com/download" method="get">
              <input type="hidden" name="id" value="FILEID123456789">
              <input type="hidden" name="export" value="download">
              <input type="hidden" name="confirm" value="t">
            </form>
        """.trimIndent()
        assertEquals(
            "https://drive.usercontent.google.com/download?id=FILEID123456789&export=download&confirm=t",
            BookLinkParser.extractDriveConfirmUrl(modernForm, "FILEID123456789")
        )

        val legacyHref = """<a href="/uc?export=download&amp;confirm=AbC123&amp;id=FILEID123456789">Download anyway</a>"""
        assertEquals(
            "https://drive.google.com/uc?export=download&confirm=AbC123&id=FILEID123456789",
            BookLinkParser.extractDriveConfirmUrl(legacyHref, "FILEID123456789")
        )
    }

    @Test
    fun bookLinkParser_formatsFileSizesAndParsesContentRange() {
        assertEquals("0 B", BookLinkParser.formatFileSize(-5))
        assertEquals("512 B", BookLinkParser.formatFileSize(512))
        assertEquals("2.0 KB", BookLinkParser.formatFileSize(2048))
        assertEquals("1.5 MB", BookLinkParser.formatFileSize((1.5 * 1024 * 1024).toLong()))
        assertEquals(1234567L, BookLinkParser.parseContentRangeTotal("bytes 0-0/1234567"))
        assertNull(BookLinkParser.parseContentRangeTotal("bytes 0-0/*"))
        assertNull(BookLinkParser.parseContentRangeTotal(null))
    }

    @Test
    fun bookPageMapper_matchesGrade10EnglishOffsetAndClampsBounds() {
        // Verified against attached 326-page G10-English-STB-2023-web.pdf:
        // Printed page 1 (Unit 1. Population Growth) = PDF page 11 -> offset = 10
        val offset = 10
        val pageCount = 326

        assertEquals(11, BookPageMapper.printedToPdfPage(printedPage = 1, offset = offset, pageCount = pageCount))
        assertEquals(47, BookPageMapper.printedToPdfPage(printedPage = 37, offset = offset, pageCount = pageCount))
        assertEquals(326, BookPageMapper.printedToPdfPage(printedPage = 316, offset = offset, pageCount = pageCount))

        // Bounds clamping
        assertEquals(326, BookPageMapper.printedToPdfPage(printedPage = 999, offset = offset, pageCount = pageCount))
        assertEquals(1, BookPageMapper.printedToPdfPage(printedPage = 1, offset = -20, pageCount = pageCount))

        // Reverse mapping
        assertEquals(1, BookPageMapper.pdfToPrintedPage(pdfPage = 11, offset = offset))
        assertEquals(316, BookPageMapper.pdfToPrintedPage(pdfPage = 326, offset = offset))
    }

    @Test
    fun bookAnnotationGeometry_normalizesDragCoordinatesAndClamps() {
        // Normal top-left to bottom-right drag
        val normal = BookAnnotationGeometry.normalizedRect(
            startX = 100f,
            startY = 200f,
            endX = 300f,
            endY = 400f,
            containerWidth = 1000f,
            containerHeight = 1000f
        )
        assertNotNull(normal)
        assertEquals(0.1, normal!!.x, 0.0001)
        assertEquals(0.2, normal.y, 0.0001)
        assertEquals(0.2, normal.width, 0.0001)
        assertEquals(0.2, normal.height, 0.0001)

        // Reverse bottom-right to top-left drag yields same positive dimensions
        val reversed = BookAnnotationGeometry.normalizedRect(
            startX = 300f,
            startY = 400f,
            endX = 100f,
            endY = 200f,
            containerWidth = 1000f,
            containerHeight = 1000f
        )
        assertNotNull(reversed)
        assertEquals(normal.x, reversed!!.x, 0.0001)
        assertEquals(normal.y, reversed.y, 0.0001)
        assertEquals(normal.width, reversed.width, 0.0001)
        assertEquals(normal.height, reversed.height, 0.0001)

        // Clamping beyond page bounds
        val clamped = BookAnnotationGeometry.normalizedRect(
            startX = -50f,
            startY = 800f,
            endX = 1200f,
            endY = 1200f,
            containerWidth = 1000f,
            containerHeight = 1000f
        )
        assertNotNull(clamped)
        assertEquals(0.0, clamped!!.x, 0.0001)
        assertEquals(0.8, clamped.y, 0.0001)
        assertEquals(1.0, clamped.width, 0.0001)
        assertEquals(0.2, clamped.height, 0.0001)

        // Tiny accidental tap/drag is ignored
        assertNull(
            BookAnnotationGeometry.normalizedRect(
                startX = 100f,
                startY = 100f,
                endX = 105f,
                endY = 105f,
                containerWidth = 1000f,
                containerHeight = 1000f
            )
        )
    }

    @Test
    fun bookAnnotationGeometry_normalizesPointAndHitTestsHighlights() {
        val point = BookAnnotationGeometry.normalizedPoint(-10f, 1500f, 1000f, 1000f)
        assertNotNull(point)
        assertEquals(0.0, point!!.first, 0.0001)
        assertEquals(1.0, point.second, 0.0001)
        assertNull(BookAnnotationGeometry.normalizedPoint(10f, 10f, 0f, 100f))

        // Inside highlight
        assertTrue(BookAnnotationGeometry.hitTestHighlight(0.25, 0.35, 0.2, 0.3, 0.2, 0.1))
        // Slightly outside but within default padding (0.015)
        assertTrue(BookAnnotationGeometry.hitTestHighlight(0.19, 0.35, 0.2, 0.3, 0.2, 0.1))
        // Clearly outside highlight
        assertFalse(BookAnnotationGeometry.hitTestHighlight(0.05, 0.35, 0.2, 0.3, 0.2, 0.1))
    }

    @Test
    fun bookAnnotationModel_hasExpectedDefaultsAndConstants() {
        val highlight = BookAnnotation(id = "h1", subjectId = "english")
        assertTrue(highlight.isHighlight)
        assertFalse(highlight.isComment)
        assertEquals(BookAnnotation.COLOR_YELLOW, highlight.color)

        val comment = BookAnnotation(
            id = "c1",
            subjectId = "english",
            type = BookAnnotation.TYPE_COMMENT,
            color = BookAnnotation.COLOR_BLUE,
            text = "Check Unit 1 definitions"
        )
        assertFalse(comment.isHighlight)
        assertTrue(comment.isComment)
        assertEquals(3, BookAnnotation.ALL_COLORS.size)
        assertEquals(2, BookAnnotation.ALL_TYPES.size)
        assertEquals(1000, BookAnnotation.MAX_COMMENT_LENGTH)
    }
}
