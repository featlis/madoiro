package jp.featlis.madoiro.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JapaneseNormalizerTest {

    @Test
    fun `nfkc normalizes fullwidth ascii and halfwidth katakana`() {
        val fullwidth = JapaneseNormalizer.normalize("ＬＩＮＥ")
        assertEquals("line", fullwidth.rawLower)
        assertEquals("line", fullwidth.compact)

        val halfwidthKana = JapaneseNormalizer.normalize("ﾗｲﾝ")
        assertEquals("ライン", halfwidthKana.rawLower)
        assertEquals("らいん", halfwidthKana.hiragana)
    }

    @Test
    fun `katakana converts to hiragana cleanly`() {
        assertEquals("らいん", JapaneseNormalizer.katakanaToHiragana("ライン"))
        assertEquals("ゆーちゅーぶ", JapaneseNormalizer.katakanaToHiragana("ユーチューブ"))
        assertEquals("ゔぃじょん", JapaneseNormalizer.katakanaToHiragana("ヴィジョン"))
    }

    @Test
    fun `romaji converts hepburn and kunrei to hiragana`() {
        assertEquals("らいん", JapaneseNormalizer.romajiToHiragana("rain"))
        assertEquals("ついった", JapaneseNormalizer.romajiToHiragana("tsuitta"))
        assertEquals("ついった", JapaneseNormalizer.romajiToHiragana("tuitta"))
        assertEquals("まっぷ", JapaneseNormalizer.romajiToHiragana("mappu"))
        assertEquals("しゃしん", JapaneseNormalizer.romajiToHiragana("syasin"))
        assertEquals("しゃしん", JapaneseNormalizer.romajiToHiragana("shashin"))
        assertEquals("きゃめら", JapaneseNormalizer.romajiToHiragana("kyamera"))
        assertEquals("ん", JapaneseNormalizer.romajiToHiragana("nn"))
        assertEquals("あんな", JapaneseNormalizer.romajiToHiragana("anna"))
        assertEquals("かんな", JapaneseNormalizer.romajiToHiragana("kanna"))
        assertEquals("かんじ", JapaneseNormalizer.romajiToHiragana("kanji"))
        assertEquals("こんや", JapaneseNormalizer.romajiToHiragana("kon'ya"))
        assertEquals("こんや", JapaneseNormalizer.normalize("kon'ya").hiragana)
        assertEquals("しゃしん", JapaneseNormalizer.romajiToHiragana("shashin"))
        assertEquals("しんぶん", JapaneseNormalizer.romajiToHiragana("shimbun"))
        assertEquals("てんぷら", JapaneseNormalizer.romajiToHiragana("tempura"))
        assertEquals("ちゃゃ", JapaneseNormalizer.romajiToHiragana("chaxya"))
        assertEquals("っゅ", JapaneseNormalizer.romajiToHiragana("xtulyu"))
        assertEquals("つづく", JapaneseNormalizer.romajiToHiragana("tsudzuku"))
        assertEquals("おーた", JapaneseNormalizer.romajiToHiragana("ohta"))
        assertEquals("おはよ", JapaneseNormalizer.romajiToHiragana("ohayo"))
    }

    @Test
    fun `combining dakuten NFC normalization and katakana range boundaries hold`() {
        val combined = JapaneseNormalizer.normalize("カ\u3099ラス\u3000ハ\u309Aン")
        assertEquals("がらす", combined.tokens[0].let { JapaneseNormalizer.katakanaToHiragana(it) })
        assertEquals("ぱん", combined.tokens[1].let { JapaneseNormalizer.katakanaToHiragana(it) })

        // Prolonged sound mark, nakaguro stay untouched by katakanaToHiragana
        assertEquals("めーる・あぷり", JapaneseNormalizer.katakanaToHiragana("メール・アプリ"))
    }

    @Test
    fun `long vowel contraction unifies chouon and vowel extensions`() {
        val yu1 = JapaneseNormalizer.normalize("ゆう").contracted
        val yu2 = JapaneseNormalizer.normalize("ゆー").contracted
        assertEquals("ゆ", yu1)
        assertEquals(yu1, yu2)

        val yt1 = JapaneseNormalizer.normalize("ゆうちゅうぶ").contracted
        val yt2 = JapaneseNormalizer.normalize("ゆーちゅーぶ").contracted
        assertEquals("ゆちゅぶ", yt1)
        assertEquals(yt1, yt2)

        val mail1 = JapaneseNormalizer.normalize("めいる").contracted
        val mail2 = JapaneseNormalizer.normalize("めーる").contracted
        assertEquals("める", mail1)
        assertEquals(mail1, mail2)

        val google1 = JapaneseNormalizer.normalize("ごうぐる").contracted
        val google2 = JapaneseNormalizer.normalize("ごーぐる").contracted
        assertEquals("ごぐる", google1)
        assertEquals(google1, google2)

        val x1 = JapaneseNormalizer.normalize("ついったー").contracted
        val x2 = JapaneseNormalizer.normalize("ついった").contracted
        assertEquals("ついった", x1)
        assertEquals(x1, x2)
    }

    @Test
    fun `dakuten stripping maps voiced and semi-voiced kana to seion`() {
        assertEquals("てれひ", JapaneseNormalizer.stripDakuten("てれび"))
        assertEquals("はひふへほ", JapaneseNormalizer.stripDakuten("ぱぴぷぺぽ"))
        assertEquals("かきくけこ", JapaneseNormalizer.stripDakuten("がぎぐげご"))
        assertEquals("う", JapaneseNormalizer.stripDakuten("ゔ"))
    }

    @Test
    fun `sokuon doubled consonants convert to small tsu`() {
        assertEquals("まっぷ", JapaneseNormalizer.romajiToHiragana("mappu"))
        assertEquals("ついった", JapaneseNormalizer.romajiToHiragana("tsuitta"))
        assertEquals("きって", JapaneseNormalizer.romajiToHiragana("kitte"))
        assertEquals("ざっし", JapaneseNormalizer.romajiToHiragana("zasshi"))
        assertEquals("まっちゃ", JapaneseNormalizer.romajiToHiragana("matcha"))
    }

    @Test
    fun `empty and symbol-only inputs normalize safely`() {
        val empty = JapaneseNormalizer.normalize("")
        assertEquals("", empty.compact)
        assertTrue(empty.tokens.isEmpty())

        val symbols = JapaneseNormalizer.normalize("  --- / ・ () 【】 !? ")
        assertEquals("", symbols.compact)
        assertTrue(symbols.tokens.isEmpty())
    }
}
