package jp.featlis.madoiro.domain.search

import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import jp.featlis.madoiro.domain.model.MatchKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyAppMatcherTest {

    private fun app(
        pkg: String,
        label: String,
        isFavorite: Boolean = false,
        favoriteOrder: Int? = null,
        isHidden: Boolean = false,
        launchCount: Int = 0,
        readingHint: String? = null,
    ): AppEntry = AppEntry(
        appKey = AppKey(pkg, "$pkg.MainActivity", 0L),
        label = label,
        readingHint = readingHint,
        indexBucket = IndexBucketResolver.resolveBucket(label, readingHint),
        isFavorite = isFavorite,
        favoriteOrder = favoriteOrder,
        isHidden = isHidden,
        launchCount = launchCount,
    )

    private val corpus = listOf(
        app("jp.naver.line.android", "LINE"),
        app("com.example.otherline", "〇〇らいん"),
        app("com.google.android.youtube", "YouTube"),
        app("com.twitter.android", "X"),
        app("com.google.android.apps.maps", "Google Maps"),
        app("com.google.android.apps.photos", "フォト"),
        app("com.example.tv", "テレビ"),
        app("com.android.settings", "設定"),
        app("com.google.android.gm", "Gmail"),
        app("com.android.chrome", "Chrome"),
        app("com.discord", "Discord"),
        app("com.spotify.music", "Spotify"),
        app("jp.ne.paypay.android.app", "PayPay"),
        app("com.example.hidden", "SecretApp", isHidden = true),
    )

    @Test
    fun `line queries across hiragana katakana halfwidth romaji fullwidth outrank substring app`() {
        val labelQueries = listOf("ＬＩＮＥ", "line")
        val aliasQueries = listOf("らいん", "ライン", "ﾗｲﾝ", "rain")
        (labelQueries + aliasQueries).forEach { query ->
            val results = FuzzyAppMatcher.search(query, corpus)
            assertTrue("Expected non-empty results for '$query'", results.isNotEmpty())
            assertEquals("Top hit for '$query' should be LINE", "LINE", results.first().app.label)
            val expectedScore = if (query in labelQueries) 1000 else 985
            assertEquals("Top hit score for '$query'", expectedScore, results.first().score)
            assertEquals(MatchKind.EXACT, results.first().matchKind)

            val other = results.firstOrNull { it.app.label == "〇〇らいん" }
            if (other != null) {
                assertTrue(
                    "LINE (${results.first().score}) must outrank 〇〇らいん (${other.score}) for '$query'",
                    results.first().score > other.score,
                )
            }
        }
    }

    @Test
    fun `youtube matches full and prefix long-vowel queries`() {
        listOf("ゆうちゅうぶ", "ゆーちゅーぶ").forEach { query ->
            val results = FuzzyAppMatcher.search(query, corpus)
            assertEquals("YouTube", results.first().app.label)
            assertEquals(985, results.first().score)
            assertEquals(MatchKind.EXACT, results.first().matchKind)
        }

        listOf("ゆう", "ゆー").forEach { query ->
            val results = FuzzyAppMatcher.search(query, corpus)
            assertEquals("YouTube", results.first().app.label)
            assertEquals(835, results.first().score)
            assertEquals(MatchKind.PREFIX, results.first().matchKind)
        }
    }

    @Test
    fun `alias dictionary resolves x maps photos settings gmail chrome discord spotify paypay`() {
        val cases = listOf(
            "tsuitta" to "X",
            "ついった" to "X",
            "ついったー" to "X",
            "mappu" to "Google Maps",
            "ちず" to "Google Maps",
            "地図" to "Google Maps",
            "syasin" to "フォト",
            "shashin" to "フォト",
            "しゃしん" to "フォト",
            "せってい" to "設定",
            "めいる" to "Gmail",
            "めーる" to "Gmail",
            "くろーむ" to "Chrome",
            "でぃすこーど" to "Discord",
            "すぽてぃふぁい" to "Spotify",
            "ぺいぺい" to "PayPay",
        )
        cases.forEach { (query, expectedLabel) ->
            val results = FuzzyAppMatcher.search(query, corpus)
            assertTrue("Expected results for '$query'", results.isNotEmpty())
            assertEquals("Expected '$expectedLabel' for '$query'", expectedLabel, results.first().app.label)
        }
    }

    @Test
    fun `subsequence matches yt to youtube`() {
        val results = FuzzyAppMatcher.search("yt", corpus)
        val yt = results.firstOrNull { it.app.label == "YouTube" }
        assertTrue(yt != null)
        assertEquals(MatchKind.SUBSEQUENCE, yt!!.matchKind)
        assertTrue(yt.score in 220..300)
    }

    @Test
    fun `fuzzy edit distance matches lne and lnie to line`() {
        val lneResults = FuzzyAppMatcher.search("lne", corpus)
        assertTrue(lneResults.any { it.app.label == "LINE" })

        val lnieResults = FuzzyAppMatcher.search("lnie", corpus)
        val lineFuzzy = lnieResults.firstOrNull { it.app.label == "LINE" }
        assertTrue("Expected fuzzy match for 'lnie' -> LINE", lineFuzzy != null)
        assertEquals(MatchKind.FUZZY, lineFuzzy!!.matchKind)
        assertEquals(200, lineFuzzy.score)
    }

    @Test
    fun `short query under 3 chars does not trigger fuzzy edit distance`() {
        val twoChar = FuzzyAppMatcher.search("xz", corpus)
        assertFalse(twoChar.any { it.matchKind == MatchKind.FUZZY })
    }

    @Test
    fun `dakuten insensitive fallback matches terehi to television with penalty`() {
        val results = FuzzyAppMatcher.search("てれひ", corpus)
        val tv = results.firstOrNull { it.app.label == "テレビ" }
        assertTrue(tv != null)
        assertEquals(980, tv!!.score)
        assertEquals(MatchKind.EXACT, tv.matchKind)
    }

    @Test
    fun `hidden apps are excluded by default and included when requested`() {
        val hiddenExcluded = FuzzyAppMatcher.search("secret", corpus, includeHidden = false)
        assertTrue(hiddenExcluded.none { it.app.label == "SecretApp" })

        val hiddenIncluded = FuzzyAppMatcher.search("secret", corpus, includeHidden = true)
        assertTrue(hiddenIncluded.any { it.app.label == "SecretApp" })
    }

    @Test
    fun `tie breaking prefers favorites then launchCount then shorter label`() {
        val tiedApps = listOf(
            app("com.a", "App Long Name", isFavorite = false, launchCount = 20),
            app("com.b", "App Mid", isFavorite = false, launchCount = 5),
            app("com.c", "App Short", isFavorite = true, favoriteOrder = 0, launchCount = 1),
            app("com.d", "App Fast", isFavorite = false, launchCount = 20),
        )
        val results = FuzzyAppMatcher.search("app", tiedApps)
        assertEquals(listOf("App Short", "App Fast", "App Long Name", "App Mid"), results.map { it.app.label })
    }

    @Test
    fun `word start match outranks substring match`() {
        val wordApps = listOf(
            app("com.sub", "MyStudioHelper"),
            app("com.word", "Android Studio"),
        )
        val results = FuzzyAppMatcher.search("stu", wordApps)
        assertEquals("Android Studio", results.first().app.label)
        assertEquals(MatchKind.WORD_START, results.first().matchKind)
        assertEquals(700, results.first().score)
    }

    @Test
    fun `japanese word start match resolves second token in katakana`() {
        val apps = listOf(
            app("com.sub", "マイフォトビューア"),
            app("com.word", "Google フォト"),
        )
        val results = FuzzyAppMatcher.search("ふぉと", apps)
        assertEquals("Google フォト", results.first().app.label)
        assertEquals(MatchKind.WORD_START, results.first().matchKind)
        assertEquals(700, results.first().score)
    }

    @Test
    fun `substring match scores 500 when inside word`() {
        val apps = listOf(app("com.sub", "MySpecialEditor"))
        val results = FuzzyAppMatcher.search("special", apps)
        assertEquals(MatchKind.SUBSTRING, results.first().matchKind)
        assertEquals(500, results.first().score)
    }

    @Test
    fun `romaji queries resolve kanji and english apps via alias and reading`() {
        val cases = listOf(
            "denwa" to app("com.android.dialer", "電話"),
            "tokei" to app("com.google.android.deskclock", "時計"),
            "dentaku" to app("com.google.android.calculator", "電卓"),
            "renrakusaki" to app("com.android.contacts", "連絡先"),
            "tenki" to app("jp.co.wni.weathernews", "ウェザーニュース"),
            "honnyaku" to app("com.google.android.apps.translate", "翻訳"),
        )
        cases.forEach { (query, entry) ->
            val results = FuzzyAppMatcher.search(query, listOf(entry))
            assertTrue("Expected match for '$query' -> ${entry.label}", results.isNotEmpty())
        }
    }

    @Test
    fun `empty and symbol queries return empty list safely`() {
        assertTrue(FuzzyAppMatcher.search("", corpus).isEmpty())
        assertTrue(FuzzyAppMatcher.search("   ", corpus).isEmpty())
        assertTrue(FuzzyAppMatcher.search("・-_/()[]", corpus).isEmpty())
    }

    @Test
    fun `actual label exact match beats alias exact match on tie`() {
        val competing = listOf(
            app("com.google.android.apps.maps", "Google Maps"),
            app("com.example.realmap", "マップ"),
        )
        val results = FuzzyAppMatcher.search("まっぷ", competing)
        assertEquals("マップ", results.first().app.label)
        assertEquals(1000, results.first().score)
        assertEquals(985, results[1].score)
    }

    @Test
    fun `contracted long vowel match incurs penalty below uncontracted exact`() {
        val competing = listOf(
            app("com.example.short", "そ"),
            app("com.example.long", "そう"),
        )
        val results = FuzzyAppMatcher.search("そう", competing)
        assertEquals("そう", results.first().app.label)
        assertEquals(1000, results.first().score)
        val shortHit = results.first { it.app.label == "そ" }
        assertTrue("Contracted score (${shortHit.score}) must stay below 1000", shortHit.score < 1000)
    }

    @Test
    fun `order-independent multi-word query and second-word typo match cleanly`() {
        val apps = listOf(
            app("com.google.android.apps.maps", "Google Maps"),
            app("com.example.studio", "Android Studio"),
        )
        val reversed = FuzzyAppMatcher.search("maps google", apps)
        assertEquals("Google Maps", reversed.first().app.label)

        val secondWordTypo = FuzzyAppMatcher.search("android studo", apps)
        assertEquals("Android Studio", secondWordTypo.first().app.label)
    }

    @Test
    fun `emoji leading label matches word start and prefix cleanly`() {
        val apps = listOf(
            app("com.example.rocket", "🚀Rocket"),
            app("com.example.sub", "MyRocketTool"),
        )
        val results = FuzzyAppMatcher.search("roc", apps)
        assertEquals("🚀Rocket", results.first().app.label)
        assertTrue(results.first().score >= 850)
    }

    @Test
    fun `best subsequence span prefers tighter span`() {
        val apps = listOf(
            app("com.example.loose", "a_very_long_b_app"),
            app("com.example.tight", "zzab"),
        )
        val results = FuzzyAppMatcher.search("ab", apps)
        assertEquals("zzab", results.first().app.label)
    }

    @Test
    fun `favorite boost does not override dakuten mismatch against exact non-favorite`() {
        val apps = listOf(
            app("com.example.clean", "てれひ", isFavorite = false),
            app("com.example.voiced", "テレビ", isFavorite = true, favoriteOrder = 0),
        )
        val results = FuzzyAppMatcher.search("てれひ", apps)
        assertEquals("てれひ", results.first().app.label)
    }

    @Test
    fun `search index handles 200 apps x 20 keystrokes well under 50ms`() {
        val largeCorpus = corpus + (1..186).map { idx ->
            app("com.example.app$idx", "サンプルアプリ_$idx App$idx")
        }
        val index = FuzzyAppMatcher.buildIndex(largeCorpus)
        val queries = listOf(
            "l", "li", "lin", "line", "g", "go", "goo", "goog", "google m", "google maps",
            "m", "ma", "map", "maps g", "ま", "まっ", "まっぷ", "さ", "さん", "サンプル",
        )
        // Warmup JIT
        repeat(2) {
            queries.forEach { FuzzyAppMatcher.search(it, index) }
        }
        val startNs = System.nanoTime()
        queries.forEach { q -> FuzzyAppMatcher.search(q, index) }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        assertTrue("Expected < 50ms for 20 indexed searches over 200 apps, got ${elapsedMs}ms", elapsedMs < 50.0)
    }
}
