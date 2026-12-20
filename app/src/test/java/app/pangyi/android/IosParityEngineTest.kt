package app.pangyi.android

import app.pangyi.android.core.ArenaLeaderboardScope
import app.pangyi.android.core.AppInterfaceLanguage
import app.pangyi.android.ui.components.extractCyrillicWordAt
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.DailyStudySpotlight
import app.pangyi.android.core.PangyiBackupCodec
import app.pangyi.android.core.PangyiRequestSigner
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.PangyiAvatar
import app.pangyi.android.core.PangyiStudyGoal
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.core.StudyArenaFallbackBuilder
import app.pangyi.android.core.TransSiberianStation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IosParityEngineTest {

    @Test
    fun chineseLookupRanksExactHelloAboveExampleSentenceMatches() {
        val candidates = listOf(
            Lexeme(
                id = "1",
                lemma = "вдуматься",
                stress = "вду́маться",
                gloss = "动词 · 仔细考虑，вдумываться во что深思，细想，~ майся хорошенько! 你好好想一想!"
            ),
            Lexeme(
                id = "2",
                lemma = "гей",
                stress = "гей",
                gloss = "感叹词 · 嘿！; 嗨！你好！; 驾！（命令马快跑）"
            ),
            Lexeme(
                id = "3",
                lemma = "привет",
                stress = "приве́т",
                gloss = "感叹词 · 你好"
            ),
            Lexeme(
                id = "4",
                lemma = "салют",
                stress = "салю́т",
                gloss = "感叹词 · 你好; 再见"
            ),
            Lexeme(
                id = "5",
                lemma = "здравствуй",
                stress = "здра́вствуй",
                gloss = "感叹词 · 你好"
            )
        )

        val ranked = SQLiteLexiconStore.rankChineseCandidates("你好", candidates)
        val topTwo = ranked.take(2).map { it.lemma }.toSet()
        assertEquals(setOf("привет", "здравствуй"), topTwo)
        assertEquals("вдуматься", ranked.last().lemma)
    }

    @Test
    fun cleanGlossRemovesLegacyRawDictionaryMarkers() {
        val cleaned = SQLiteLexiconStore.cleanGloss("普通名词 #:2)нарицательная #::3)стоимость")
        assertFalse(cleaned.contains("#:"))
        assertTrue(cleaned.contains("2)"))
    }

    @Test
    fun dailySpotlightMatchesIosCurated24Words() {
        assertEquals(24, DailyStudySpotlight.words.size)
        val today = DailyStudySpotlight.wordOfDay(LocalDate.of(2026, 5, 1), offset = 0)
        val next = DailyStudySpotlight.wordOfDay(LocalDate.of(2026, 5, 1), offset = 1)
        assertTrue(today.russianStressed.isNotBlank())
        assertTrue(today.meaningZh.isNotBlank())
        assertTrue(today.exampleRuStressed.isNotBlank())
        assertTrue(today.id != next.id)
    }

    @Test
    fun transSiberianArenaParityStationsAvatarsAndFallback() {
        assertEquals(7, TransSiberianStation.entries.size)
        assertEquals(12, PangyiAvatar.entries.size)
        assertEquals(TransSiberianStation.VLADIVOSTOK, TransSiberianStation.forTotalSeconds(0))
        assertEquals(TransSiberianStation.BAIKAL, TransSiberianStation.forTotalSeconds(60 * 60))
        assertEquals(TransSiberianStation.BAIKONUR, TransSiberianStation.forTotalSeconds(3600 * 60))

        val board = StudyArenaFallbackBuilder.build(
            scope = ArenaLeaderboardScope.TODAY,
            goal = PangyiStudyGoal.ALL,
            displayName = "测试同学",
            avatarId = PangyiAvatar.COSMONAUT.id,
            studyGoal = PangyiStudyGoal.CET4.id,
            mottoRu = "Зна́ние — си́ла",
            myTodaySeconds = 1800,
            myWeekSeconds = 1800,
            myTotalSeconds = 3600
        )
        assertTrue(board.isOfflineFallback)
        assertTrue(board.entries.size >= 8)
        assertTrue(board.myEntry != null)
        assertEquals("1小时30分", StudyArenaFallbackBuilder.formatDuration(5400))
    }

    @Test
    fun interfaceLanguageBackupRoundTrip() {
        val prefs = AppPreferences(interfaceLanguage = AppInterfaceLanguage.RUSSIAN)
        assertTrue(prefs.usesRussianUi)
        val encoded = PangyiBackupCodec.encode(prefs)
        val decoded = PangyiBackupCodec.decode(encoded).getOrThrow()
        assertEquals(AppInterfaceLanguage.RUSSIAN.name, decoded.interfaceLanguage)
    }

    @Test
    fun extractCyrillicWordAtStripsStress() {
        val sentence = "Приве́т, университет!"
        assertEquals("Привет", extractCyrillicWordAt(sentence, 2))
        assertEquals("университет", extractCyrillicWordAt(sentence, 12))
        assertEquals(null, extractCyrillicWordAt("Hello world", 2))
    }

    @Test
    fun pyHmacV1MatchesCloudflareWorkerBitForBit() {
        // Exact golden vectors generated directly by pangyi-ios/backend/src/security_guard.mjs
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            PangyiRequestSigner.sha256Hex("")
        )
        assertEquals(
            "6f8a54845639df7d6db8777c8cfd22c7aea159ce8cdfd92576612f439465cf28",
            PangyiRequestSigner.computeSignature(
                method = "GET",
                pathOrUrl = "/v1/arena/leaderboard?scope=today&goal=all",
                timestamp = "1766100000",
                nonce = "0123456789abcdef0123456789abcdef",
                rawBody = ""
            )
        )
        assertEquals(
            "9b6dd798c1b104769d6a123d0ef5f814d4da1cf56ab9d6a74a773b24a1b2df18",
            PangyiRequestSigner.computeSignature(
                method = "POST",
                pathOrUrl = "/v1/study/heartbeat",
                timestamp = "1766100000",
                nonce = "fedcba9876543210fedcba9876543210",
                rawBody = """{"delta_seconds":60,"activity":"review"}"""
            )
        )
    }
}
