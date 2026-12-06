# Madoiro（窓色）

時間帯で移ろう窓の光と別府湾をモチーフにした、ミニマルで多機能な Android ホームアプリ（ランチャー）です。

## 主な機能

- **窓色の光と時間帯パレット**
  - 5つの時間帯パレット（夜明け・朝・昼・夕・夜）を OKLab 色空間でなめらかに補間し、WCAG コントラスト保護を備えた配色を自動生成します。
  - 2種類の背景（別府湾シェイプ背景 / 端末の壁紙写真モード）、光の強さ・動きの調整、自動アンビエント表示（誤タップ防止デバウンス付き）、縦・横画面の両レイアウトに対応しています。
- **最小権限設計**
  - `QUERY_ALL_PACKAGES` を使用せず、`<queries>` 宣言のみで起動可能な外部アプリを列挙します。
  - カレンダー予定（`READ_CALENDAR`）・おおよその位置情報（`ACCESS_COARSE_LOCATION`）・天気取得（`INTERNET`）はすべて任意機能であり、未許可時やオフライン時でもランチャーの主要機能は問題なく動作します。
- **高速アプリ起動と日本語あいまい検索**
  - ひらがな・カタカナ・ヘボン式/訓令式ローマ字・長音揺れ・濁点無視・端末別名辞書に対応した日本語あいまい検索を搭載しています。
  - LRU アイコンキャッシュ、触覚フィードバック、お気に入り（最大8件・並び替え対応）、アプリ非表示と Undo（再表示）管理を備えています。
- **次の一手 & 予定・電車・天気の詳細シート**
  - カレンダー予定（進行中・今日の残り・明日の最初の予定）を統合表示します。
  - Open-Meteo 天気（30分 TTL キャッシュ＋オフラインフォールバック、固定都市・カスタム緯度経度・現在地対応）を表示します。
  - 別府↔高城（JR九州）プリセット時刻表と 2026–2028 年祝日表を内蔵し、位置優先／16:30 自動判定、大分乗換の表示切替、端末内での時刻表編集・プリセット復元に対応しています。
- **復旧保護とガイド**
  - 短時間の連続クラッシュを検知して最小構成で起動するセーフモード画面（`SafeModeActivity`）と、標準ホームアプリの切替・復帰ガイドを備えています。

## 構成モジュール

- `:core:domain` — Pure Kotlin ドメインロジック（時間帯パレット・OKLab 補間、日本語あいまい検索、次の一手ルールエンジン、時刻表・祝日判定）
- `:core:data` — Android データ層（Room 時刻表/別名 DB、DataStore 設定、アイコン LRU キャッシュ、Open-Meteo クライアント、カレンダー/位置情報プロバイダー、触覚フィードバック）
- `:app` — Jetpack Compose UI（ホーム、ドロワー、検索、詳細シート、設定/時刻表編集、セーフモード）

## ビルド・テスト環境

- **JDK**: 17
- **Android SDK**: `compileSdk 35` / `targetSdk 35` / `minSdk 26`

```bash
./gradlew :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug
```

Windows PowerShell の場合は `./gradlew` の代わりに `.\gradlew.bat` を使用してください。

## ライセンスとデータ出典

- **ライセンス**: [GNU General Public License v3.0](LICENSE)
- **天気データ**: Weather data by [Open-Meteo.com](https://open-meteo.com/) ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/))
- **電車時刻表プリセット出典**: JR九州公式駅別時刻表（`app/src/main/assets/timetable/beppu_takajo_preset.json`）
- **国民の祝日データ**: 内閣府公表 2026–2028 年祝日表（`app/src/main/assets/timetable/jp_holidays_2026_2028.json`）
