package jp.featlis.madoiro.domain.search

import java.text.Normalizer
import java.util.Locale

/**
 * Curated offline dictionary providing Japanese reading overrides for Kanji app titles
 * and bilingual search aliases for popular Android & Japanese apps.
 */
object BuiltinAliasDictionary {

    private val KANJI_READINGS: Map<String, String> = mapOf(
        "設定" to "せってい",
        "電話" to "でんわ",
        "時計" to "とけい",
        "写真" to "しゃしん",
        "電卓" to "でんたく",
        "連絡先" to "れんらくさき",
        "地図" to "ちず",
        "天気" to "てんき",
        "音楽" to "おんがく",
        "動画" to "どうが",
        "歩数計" to "ほすうけい",
        "防災" to "ぼうさい",
        "乗換案内" to "のりかえあんない",
        "乗換" to "のりかえ",
        "ファイル" to "ふぁいる",
        "カメラ" to "かめら",
        "カレンダー" to "かれんだー",
        "メッセージ" to "めっせーじ",
        "メール" to "めーる",
        "翻訳" to "ほんやく",
        "録音" to "ろくおん",
        "メモ" to "めも",
        "ブラウザ" to "ぶらうざ",
        "通知" to "つうち",
        "ニュース" to "にゅーす",
        "交通" to "こうつう",
        "路線図" to "ろせんず",
        "家計簿" to "かけいぼ",
        "辞書" to "じしょ",
        "健康" to "けんこう",
    )

    private val LABEL_ALIASES: Map<String, List<String>> = mapOf(
        "line" to listOf("らいん", "ライン", "チャット", "トーク"),
        "youtube" to listOf("ゆーちゅーぶ", "ゆうちゅうぶ", "動画", "どうが"),
        "youtube music" to listOf("ゆーちゅーぶみゅーじっく", "おんがく", "音楽"),
        "x" to listOf("ついった", "ついったー", "えっくす", "twitter", "x"),
        "twitter" to listOf("ついった", "ついったー", "えっくす", "x"),
        "maps" to listOf("ちず", "地図", "まっぷ", "ナビ", "google maps"),
        "google maps" to listOf("ちず", "地図", "まっぷ", "ナビ", "maps"),
        "マップ" to listOf("ちず", "地図", "まっぷ", "ナビ", "maps", "google maps"),
        "地図" to listOf("ちず", "まっぷ", "ナビ", "maps"),
        "photos" to listOf("しゃしん", "写真", "ふぉと", "ギャラリー", "google photos"),
        "google photos" to listOf("しゃしん", "写真", "ふぉと", "ギャラリー", "photos"),
        "フォト" to listOf("しゃしん", "写真", "ふぉと", "ギャラリー", "photos"),
        "写真" to listOf("しゃしん", "ふぉと", "ギャラリー", "photos"),
        "gmail" to listOf("めーる", "めいる", "じーめーる", "mail"),
        "メール" to listOf("めーる", "めいる", "mail", "gmail"),
        "chrome" to listOf("くろーむ", "ブラウザ", "ネット", "web"),
        "settings" to listOf("せってい", "設定", "config"),
        "設定" to listOf("せってい", "settings", "config"),
        "phone" to listOf("でんわ", "電話", "通話", "call"),
        "電話" to listOf("でんわ", "通話", "phone", "call"),
        "clock" to listOf("とけい", "時計", "アラーム", "タイマー"),
        "時計" to listOf("とけい", "アラーム", "タイマー", "clock"),
        "calculator" to listOf("でんたく", "電卓", "計算", "calc"),
        "電卓" to listOf("でんたく", "計算", "calc", "calculator"),
        "contacts" to listOf("れんらくさき", "連絡先", "電話帳"),
        "連絡先" to listOf("れんらくさき", "電話帳", "contacts"),
        "calendar" to listOf("かれんだー", "カレンダー", "予定", "スケジュール"),
        "カレンダー" to listOf("かれんだー", "予定", "スケジュール", "calendar"),
        "camera" to listOf("かめら", "カメラ", "撮影"),
        "カメラ" to listOf("かめら", "撮影", "camera"),
        "messages" to listOf("めっせーじ", "メッセージ", "sms"),
        "メッセージ" to listOf("めっせーじ", "sms", "messages"),
        "discord" to listOf("でぃすこーど", "ディスコ", "通話", "チャット"),
        "instagram" to listOf("いんすたぐらむ", "インスタ", "しゃしん", "写真"),
        "spotify" to listOf("すぽてぃふぁい", "音楽", "おんがく", "ストリーム"),
        "slack" to listOf("すらっく", "チャット", "仕事"),
        "notion" to listOf("のーしょん", "メモ", "ノート"),
        "paypay" to listOf("ぺいぺい", "ペイペイ", "決済", "支払い"),
        "amazon" to listOf("あまぞん", "アマゾン", "通販", "買い物"),
        "amazon shopping" to listOf("あまぞん", "アマゾン", "通販", "買い物"),
        "rakuten" to listOf("らくてん", "楽天", "買い物"),
        "楽天市場" to listOf("らくてんいちば", "らくてん", "rakuten", "買い物"),
        "files" to listOf("ふぁいる", "ファイル", "フォルダ"),
        "ファイル" to listOf("ふぁいる", "フォルダ", "files"),
        "drive" to listOf("どらいぶ", "ドライブ", "google drive"),
        "google drive" to listOf("どらいぶ", "ドライブ", "drive"),
        "keep" to listOf("きーぷ", "メモ", "google keep"),
        "google keep" to listOf("きーぷ", "メモ", "keep"),
        "keep notes" to listOf("きーぷ", "メモ", "keep"),
        "play store" to listOf("ぷれいすとあ", "ストア", "アプリ"),
        "google play store" to listOf("ぷれいすとあ", "ストア", "アプリ"),
        "weather" to listOf("てんき", "天気", "きしょう"),
        "天気" to listOf("てんき", "weather"),
        "translate" to listOf("ほんやく", "翻訳", "google translate"),
        "google translate" to listOf("ほんやく", "翻訳", "translate"),
        "翻訳" to listOf("ほんやく", "translate"),
        "weathernews" to listOf("うぇざーにゅーす", "天気", "てんき", "防災"),
        "ウェザーニュース" to listOf("うぇざーにゅーす", "天気", "てんき", "防災"),
        "yahoo" to listOf("やふー", "ヤフー", "検索", "ニュース"),
        "yahoo! japan" to listOf("やふー", "ヤフー", "検索", "ニュース"),
        "netflix" to listOf("ねっとふりっくす", "ネトフリ", "映画", "動画"),
        "kindle" to listOf("きんどる", "キンドル", "読書", "本"),
        "github" to listOf("ぎっとはぶ", "ギットハブ", "コード"),
        "tailscale" to listOf("てーるすけーる", "vpn"),
        "termux" to listOf("たーまっくす", "ターミナル", "端末"),
        "乗換案内" to listOf("のりかえあんない", "のりかえ", "電車", "経路"),
        "yahoo!乗換案内" to listOf("のりかえあんない", "のりかえ", "電車", "経路"),
        "音楽" to listOf("おんがく", "music"),
        "動画" to listOf("どうが", "video"),
        "歩数計" to listOf("ほすうけい", "歩数", "健康"),
        "防災" to listOf("ぼうさい", "避難", "地震"),
        "テレビ" to listOf("てれび", "tv"),
        "tiktok" to listOf("てぃっくとっく", "動画", "どうが"),
        "facebook" to listOf("ふぇいすぶっく", "sns"),
        "threads" to listOf("すれっず", "sns"),
        "zoom" to listOf("ずーむ", "会議", "通話"),
        "microsoft teams" to listOf("ちーむず", "teams", "会議"),
        "outlook" to listOf("あうとるっく", "めーる", "めいる", "メール"),
        "onenote" to listOf("わんのーと", "メモ", "ノート"),
        "dropbox" to listOf("どろっぷぼっくす", "クラウド"),
        "bitwarden" to listOf("びっとわーでん", "パスワード"),
        "1password" to listOf("わんぱすわーど", "パスワード"),
        "obsidian" to listOf("おぶしでぃあん", "メモ", "ノート"),
        "vlc" to listOf("ぶいえるしー", "動画", "どうが", "再生"),
        "radiko" to listOf("らじこ", "ラジオ", "音楽"),
        "abema" to listOf("あべま", "アベマ", "テレビ", "動画"),
        "tver" to listOf("てぃーばー", "テレビ", "見逃し"),
        "ニコニコ" to listOf("にこにこ", "niconico", "動画"),
        "niconico" to listOf("にこにこ", "ニコニコ", "動画"),
        "pixiv" to listOf("ぴくしぶ", "イラスト"),
        "メルカリ" to listOf("めるかり", "mercari", "フリマ"),
        "mercari" to listOf("めるかり", "メルカリ", "フリマ"),
        "モバイルsuica" to listOf("すいか", "suica", "交通", "電車"),
        "suica" to listOf("すいか", "交通", "電車"),
        "モバイルpasmo" to listOf("ぱすも", "pasmo", "交通", "電車"),
        "d払い" to listOf("でぃーばらい", "決済", "支払い"),
        "aupay" to listOf("えーゆーぺい", "決済", "支払い"),
        "uber" to listOf("うーばー", "タクシー", "配車"),
        "uber eats" to listOf("うーばーいーつ", "出前", "宅配"),
        "google" to listOf("ぐーぐる", "ごーぐる", "ごうぐる", "検索"),
        "gemini" to listOf("じぇみに", "ジェミニ", "ai"),
        "chatgpt" to listOf("ちゃっとじーぴーてぃー", "ai"),
        "claude" to listOf("くろーど", "ai"),
        "recorder" to listOf("ろくおん", "録音", "ボイスレコーダー"),
        "notes" to listOf("めも", "メモ", "ノート"),
        "メモ" to listOf("めも", "ノート", "notes"),
    )

    private val PACKAGE_ALIASES: Map<String, List<String>> = mapOf(
        "jp.naver.line.android" to listOf("らいん", "ライン", "line", "チャット", "トーク"),
        "com.google.android.youtube" to listOf("ゆーちゅーぶ", "ゆうちゅうぶ", "動画", "どうが"),
        "com.twitter.android" to listOf("ついった", "ついったー", "えっくす", "twitter", "x"),
        "com.google.android.apps.maps" to listOf("ちず", "地図", "まっぷ", "ナビ", "maps"),
        "com.google.android.apps.photos" to listOf("しゃしん", "写真", "ふぉと", "ギャラリー", "photos"),
        "com.google.android.gm" to listOf("めーる", "めいる", "じーめーる", "mail", "gmail"),
        "com.android.chrome" to listOf("くろーむ", "ブラウザ", "ネット", "web", "chrome"),
        "com.android.settings" to listOf("せってい", "設定", "settings", "config"),
        "com.android.dialer" to listOf("でんわ", "電話", "通話", "phone"),
        "com.google.android.dialer" to listOf("でんわ", "電話", "通話", "phone"),
        "com.google.android.deskclock" to listOf("とけい", "時計", "アラーム", "タイマー"),
        "com.android.deskclock" to listOf("とけい", "時計", "アラーム", "タイマー"),
        "com.google.android.calculator" to listOf("でんたく", "電卓", "計算", "calc"),
        "com.android.calculator2" to listOf("でんたく", "電卓", "計算", "calc"),
        "com.google.android.contacts" to listOf("れんらくさき", "連絡先", "電話帳"),
        "com.android.contacts" to listOf("れんらくさき", "連絡先", "電話帳"),
        "com.google.android.calendar" to listOf("かれんだー", "カレンダー", "予定", "スケジュール"),
        "com.google.android.apps.messaging" to listOf("めっせーじ", "メッセージ", "sms"),
        "com.discord" to listOf("でぃすこーど", "ディスコ", "通話", "チャット"),
        "com.instagram.android" to listOf("いんすたぐらむ", "インスタ", "しゃしん", "写真"),
        "com.spotify.music" to listOf("すぽてぃふぁい", "音楽", "おんがく"),
        "com.slack" to listOf("すらっく", "チャット", "仕事"),
        "notion.id" to listOf("のーしょん", "メモ", "ノート"),
        "jp.ne.paypay.android.app" to listOf("ぺいぺい", "ペイペイ", "決済", "支払い"),
        "com.google.android.apps.docs" to listOf("どらいぶ", "ドライブ", "drive"),
        "com.google.android.keep" to listOf("きーぷ", "メモ", "keep"),
        "com.android.vending" to listOf("ぷれいすとあ", "ストア", "アプリ", "play store"),
        "com.google.android.apps.translate" to listOf("ほんやく", "翻訳", "translate"),
        "jp.co.wni.weathernews" to listOf("うぇざーにゅーす", "天気", "てんき", "防災"),
        "com.netflix.mediaclient" to listOf("ねっとふりっくす", "ネトフリ", "映画", "動画"),
        "com.amazon.kindle" to listOf("きんどる", "キンドル", "読書", "本"),
        "com.github.android" to listOf("ぎっとはぶ", "ギットハブ", "コード"),
        "com.tailscale.ipn" to listOf("てーるすけーる", "vpn"),
        "com.termux" to listOf("たーまっくす", "ターミナル", "端末"),
    )

    private val KEY_STRIP_REGEX = Regex("[\\s\\p{P}\\p{S}\\uFE0F\\u200D]+")

    private val NORMALIZED_KANJI_READINGS: Map<String, String> by lazy {
        buildMap {
            KANJI_READINGS.forEach { (k, v) ->
                val exact = normalizeKey(k)
                put(exact, v)
                val compact = compactKey(exact)
                if (compact.isNotEmpty() && compact !in this) {
                    put(compact, v)
                }
            }
        }
    }

    private val KANJI_PREFIX_ENTRIES: List<Pair<String, String>> by lazy {
        NORMALIZED_KANJI_READINGS.entries
            .sortedByDescending { it.key.length }
            .map { it.key to it.value }
    }

    private val NORMALIZED_LABEL_ALIASES: Map<String, List<String>> by lazy {
        buildMap<String, LinkedHashSet<String>> {
            LABEL_ALIASES.forEach { (k, vals) ->
                val exact = normalizeKey(k)
                getOrPut(exact) { LinkedHashSet() }.addAll(vals)
                val compact = compactKey(exact)
                if (compact.isNotEmpty()) {
                    getOrPut(compact) { LinkedHashSet() }.addAll(vals)
                }
            }
        }.mapValues { it.value.toList() }
    }

    private val NORMALIZED_CACHE: Map<String, NormalizedForms> by lazy {
        buildMap {
            fun cache(s: String) {
                if (s.isNotEmpty() && s !in this) {
                    put(s, JapaneseNormalizer.normalize(s))
                }
            }
            KANJI_READINGS.values.forEach(::cache)
            LABEL_ALIASES.values.flatten().forEach(::cache)
            PACKAGE_ALIASES.values.flatten().forEach(::cache)
        }
    }

    fun readingForLabel(label: String): String? {
        val key = normalizeKey(label)
        NORMALIZED_KANJI_READINGS[key]?.let { return it }
        val compact = compactKey(key)
        return if (compact.isNotEmpty()) NORMALIZED_KANJI_READINGS[compact] else null
    }

    /**
     * Longest prefix match in [KANJI_READINGS] after NFKC + symbol/whitespace stripping.
     */
    fun longestPrefixReading(label: String): String? {
        val key = normalizeKey(label)
        if (key.isEmpty()) return null
        val compact = compactKey(key)
        for ((prefix, reading) in KANJI_PREFIX_ENTRIES) {
            if (key.startsWith(prefix) || (compact.isNotEmpty() && compact.startsWith(prefix))) {
                return reading
            }
        }
        return null
    }

    fun aliasesFor(label: String, packageName: String? = null): List<String> {
        val labelKey = normalizeKey(label)
        val labelCompact = compactKey(labelKey)
        val pkgKey = packageName?.trim()?.lowercase(Locale.ROOT)
        val combined = LinkedHashSet<String>()
        NORMALIZED_LABEL_ALIASES[labelKey]?.let(combined::addAll)
        if (labelCompact.isNotEmpty() && labelCompact != labelKey) {
            NORMALIZED_LABEL_ALIASES[labelCompact]?.let(combined::addAll)
        }
        if (pkgKey != null) {
            PACKAGE_ALIASES[pkgKey]?.let(combined::addAll)
        }
        readingForLabel(label)?.let(combined::add)
        return combined.toList()
    }

    fun normalizedFormFor(text: String): NormalizedForms {
        return NORMALIZED_CACHE[text] ?: JapaneseNormalizer.normalize(text)
    }

    private fun normalizeKey(text: String): String =
        Normalizer.normalize(Normalizer.normalize(text, Normalizer.Form.NFKC), Normalizer.Form.NFC)
            .lowercase(Locale.ROOT)
            .trim()

    private fun compactKey(normalizedKey: String): String =
        normalizedKey.replace(KEY_STRIP_REGEX, "")
}
