package jp.featlis.madoiro.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexBucketResolverTest {

    @Test
    fun `kanji dictionary readings resolve to expected gojuon rows`() {
        assertEquals("さ", IndexBucketResolver.resolveBucket("設定"))
        assertEquals("た", IndexBucketResolver.resolveBucket("電話"))
        assertEquals("さ", IndexBucketResolver.resolveBucket("写真"))
        assertEquals("ら", IndexBucketResolver.resolveBucket("連絡先"))
    }

    @Test
    fun `dakuten handakuten and small kana fold into base rows`() {
        assertEquals("か", IndexBucketResolver.resolveBucket("がっこう"))
        assertEquals("は", IndexBucketResolver.resolveBucket("ぱそこん"))
        assertEquals("や", IndexBucketResolver.resolveBucket("ゃきゅう"))
        assertEquals("か", IndexBucketResolver.resolveBucket("ガラス"))
        assertEquals("は", IndexBucketResolver.resolveBucket("パズドラ"))
    }

    @Test
    fun `ascii letters resolve to uppercase A through Z`() {
        assertEquals("L", IndexBucketResolver.resolveBucket("LINE"))
        assertEquals("Y", IndexBucketResolver.resolveBucket("youtube"))
        assertEquals("A", IndexBucketResolver.resolveBucket("ａｍａｚｏｎ"))
    }

    @Test
    fun `digits and unmapped kanji fall back to hash bucket while leading symbols and brackets are skipped`() {
        assertEquals("#", IndexBucketResolver.resolveBucket("1Password"))
        assertEquals("#", IndexBucketResolver.resolveBucket("未登録漢字"))
        assertEquals("#", IndexBucketResolver.resolveBucket(""))
        assertEquals("#", IndexBucketResolver.resolveBucket("★【】"))
        assertEquals("あ", IndexBucketResolver.resolveBucket("★お気に入り"))
        assertEquals("B", IndexBucketResolver.resolveBucket("[Beta] Chrome"))
        assertEquals("C", IndexBucketResolver.resolveBucket("[Chrome]"))
        assertEquals("さ", IndexBucketResolver.resolveBucket("【設定】公式アプリ"))
        assertEquals("さ", IndexBucketResolver.resolveBucket("「設定」ガイド"))
    }

    @Test
    fun `readingHint takes precedence over dictionary prefix and label head`() {
        assertEquals("な", IndexBucketResolver.resolveBucket("謎アプリ", readingHint = "なぞあぷり"))
        // Even when label matches kanji reading dictionary ("せってい"), non-empty readingHint wins
        assertEquals("あ", IndexBucketResolver.resolveBucket("設定", readingHint = "おぷしょん"))
        // Longest dictionary prefix resolves compound kanji titles
        assertEquals("な", IndexBucketResolver.resolveBucket("乗換案内ガイド"))
    }

    @Test
    fun `bucket ordering follows gojuon then A-Z then hash`() {
        val buckets = IndexBucketResolver.ORDERED_BUCKETS
        assertEquals("あ", buckets.first())
        assertEquals("#", buckets.last())
        assertEquals(10 + 26 + 1, buckets.size)
        assertTrue(IndexBucketResolver.bucketOrder("あ") < IndexBucketResolver.bucketOrder("わ"))
        assertTrue(IndexBucketResolver.bucketOrder("わ") < IndexBucketResolver.bucketOrder("A"))
        assertTrue(IndexBucketResolver.bucketOrder("Z") < IndexBucketResolver.bucketOrder("#"))
    }
}
