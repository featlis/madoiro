# Madoiro 実機パフォーマンス計測ガイド（v0.1.1-debug）

このドキュメントは、Madoiro の実機パフォーマンス計測（シナリオ①〜⑦）を実施するための手順書・許容目安・結果の読み方・超過時の追加最適化方針をまとめたものです。

対象補助スクリプト: [`docs/measure-device-perf.ps1`](measure-device-perf.ps1)

---

## 1. 事前準備

1. **端末側設定**:
   - Android 実機の「設定 ＞ 開発者向けオプション ＞ USB デバッグ」を ON にし、PC と接続して RSA 許可を承認する。
   - `adb devices` を実行し、状態が `device` であることを確認する。
2. **APK インストール**（`v0.1.0-debug` からの上書き確認を兼ねる場合はアンインストールせず `-r` で上書き）:
   ```powershell
   adb install -r app-debug.apk
   ```
   - Release ページからダウンロードした `app-debug.apk` の SHA-256（`998AD80433608E1652D4C71290E95BBD66910CC9F6C336200C03CB210BCB69D9`）を事前に確認する。
3. **計測条件の統一**:
   - 端末を充電ケーブルから一時的に外すか、バックグラウンド同期・他アプリの動作を止めて 10 秒間のアイドル状態がぶれないようにする。
   - シナリオごとの指定がない限り、既定設定（光強度 **「中」** / 光の動き **「漂う」** / 同じ壁紙・お気に入り状態）で計測する。
   - Madoiro を標準ホームに設定しておく（特に⑥・⑦のホーム復帰検証時）。

---

## 2. スクリプト実行方法

リポジトリルートで PowerShell 5.1 以上から実行します。

```powershell
# 全シナリオ（①〜⑦）を対話形式で計測し、Markdown レポートを保存
.\docs\measure-device-perf.ps1 -OutputMarkdown perf-results.md

# 特定のシナリオのみ計測（例: ① と ② のみ）
.\docs\measure-device-perf.ps1 -Scenarios 1,2

# 複数端末が接続されている場合は -Serial を指定
.\docs\measure-device-perf.ps1 -Serial YOUR_DEVICE_SERIAL -OutputMarkdown perf-results.md
```

スクリプトは各シナリオで以下を自動取得します：
1. `dumpsys gfxinfo jp.featlis.madoiro.debug reset` 後、**10 秒間** の `/proc/<pid>/stat`（`utime + stime`）と `getconf CLK_TCK` から 1 コア換算平均 **CPU%** を算出。
2. 10 秒後の `dumpsys gfxinfo` から **Total frames rendered / Janky frames (%) / 50th・90th・95th・99th percentile (ms)** を抽出。
3. `dumpsys meminfo jp.featlis.madoiro.debug` を **3 回（1 秒間隔）** 採取し、**中央値**（Total PSS / Java Heap / Native Heap / Graphics / Views / AppContexts）を算出。

補助指標（アプリ内表示）:
- アプリ内「設定 ＞ ホーム設定・診断」にある **アイコンキャッシュ計測** から `使用容量 KB / ヒット率 / 退避回数 / P50・P95 読込遅延` も確認できます。

---

## 3. シナリオ別 操作手順（①〜⑦）

| シナリオ | 端末上で行う操作 | 確認ポイント |
|---|---|---|
| **① ホーム常駐（静止/なし）** | クイックシートまたは設定で光の動きを「静止」または「なし」にし、ホーム画面で 3〜5 秒静止してから Enter | 光アニメ停止により CPU% ≈ 0%、10 秒間の描画フレーム増分が ≤ 2 であること |
| **② ホーム常駐（光 中・漂う ON）** | 光の強さ「中」・光の動き「漂う」でホーム画面を表示し、3〜5 秒そのままにして Enter | 動的ライティング動作中の CPU%・Graphics PSS・フレーム時間が目安内であること |
| **③ アンビエント表示（水平線呼吸のみ）** | 設定またはクイックシートの「アンビエント表示を今すぐ試す」を押し、アンビエント状態で Enter | 背面光停止＋7.2秒周期の水平線呼吸のみで低負荷に収まること |
| **④ ドロワー表示（全件スクロール/インデックス操作）** | ドロワーを開いた状態で Enter を押し、**続く 10 秒間**に一覧の上下スクロールと右端インデックスの連続スクラブを実施（その後 3 秒静止して meminfo 自動採取） | アイコン描画・インデックス追従時のジャンク率・Graphics PSS・キャッシュ上限が適切であること |
| **⑤ 検索画面（待機 / 連続入力・波ローダー）** | 検索画面を開いて Enter を押し、**続く 10 秒間**に文字の連続入力と削除を数回実施（その後そのまま待機） | 検索波ローダーと最上位候補光の収束アニメ中の CPU%・フレーム時間・レイアウト無ガタつきを確認 |
| **⑥ 負荷往復後（ドロワー×10・検索×10・回転×5 → ホーム）** | 実際にドロワー開閉×10・検索開閉×10・画面回転（設定または端末回転）×5 を行った後、ホームに戻り 3 秒待ってから Enter | メモリ増加が初期値比で許容内、かつ `AppContexts == 1`（Activity/Context リーク 0）であること |
| **⑦ バックグラウンド（他アプリ切替 30秒後）** | 端末の「設定」など他アプリに切り替えてから Enter（スクリプトが 30 秒自動待機後に計測） | キャッシュ縮小（`onTrimMemory`）が効き、CPU ≈ 0%・0 frames・PSS ≤ 70 MB になること |

---

## 4. ランチャーとしての許容目安（Debug ビルド基準）

> **注意**: Debug ビルドは非難読化および Compose ツール情報を含むため、Release ビルドより Total PSS が **約 15〜25 MB 高く** 出ます。下記許容目安はこの Debug ビルドの増加分を見込んだ値です。

| 計測シナリオ | Total PSS 許容目安 | Graphics 内訳目安 | CPU 使用率目安（1コア換算） | フレーム / ジャンク目安 |
|---|---|---|---|---|
| **① ホーム常駐（静止/なし・省電力・アニメ無効）** | **≤ 90 MB**（目標 ≤ 75 MB） | ≤ 20 MB | **≤ 0.5%**（実質 0%） | 10秒間フレーム増分 **≤ 2**（完全静止） |
| **② ホーム常駐（光「中・漂う」動的ライティングON）** | **≤ 105 MB**（目標 ≤ 85 MB） | ≤ 28 MB | **≤ 4.0%**（目標 ≤ 2.5%） | 90th ≤ 8ms / 95th ≤ 12ms / Janky **≤ 2%** |
| **③ ホーム常駐（アンビエント時・水平線呼吸のみ）** | **≤ 95 MB**（目標 ≤ 80 MB） | ≤ 22 MB | **≤ 1.5%**（目標 ≤ 1.0%） | 95th ≤ 10ms / Janky **≤ 1%** |
| **④ ドロワー表示（全件スクロール / インデックススクラブ）** | **≤ 135 MB**（目標 ≤ 115 MB） | ≤ 35 MB | 操作中ピーク ≤ 25%・静止後 **≤ 1.0%** | 90th ≤ 12ms / 95th ≤ 16ms / Janky **≤ 5%** |
| **⑤ 検索画面（待機 / 連続入力・波ローダー動作）** | **≤ 125 MB**（目標 ≤ 105 MB） | ≤ 30 MB | 待機 **≤ 2.5%**・入力ピーク ≤ 20% | 95th ≤ 14ms / Janky **≤ 3%** |
| **⑥ 負荷往復後（ドロワー×10・検索×10・回転×5 → ホーム）** | ①/② 初期値比 **≤ +15 MB** | 増分 ≤ +5 MB | 復帰3秒後 **≤ 4.0%**（静止時 ≤ 0.5%） | **`AppContexts == 1`**（リーク 0） |
| **⑦ バックグラウンド（他アプリへ切替 30 秒後）** | **≤ 70 MB**（キャッシュ縮小確認） | ≤ 10 MB | **≤ 0.2%**（完全停止） | **0 frames** |

---

## 5. 各指標の読み方

- **Total PSS (`TOTAL PSS`)**: 共有ライブラリを比例配分した実メモリ使用量（KB 出力を MB 換算）。端末全体のメモリ圧迫度を示す主指標。
- **Java Heap / Native Heap**: Kotlin/ART オブジェクト量 vs Skia/Bitmap・Room・ネイティブ確保量。
- **Graphics**: GPU テクスチャ・サーフェス・シェーダ用メモリ（Step 4 の `Modifier.blur` 撤去と `drawWithCache` 化、Step 5 のアイコンサイズ 44dp/144px 制限で抑制）。
- **Views / AppContexts**: 現在生存中の Android `View` 数と `Context`/`Activity` 数。負荷往復後（⑥）に **`AppContexts > 1`** となる場合は Activity リークの疑いがあります。
- **1 コア換算 CPU%**:
  $$\mathrm{CPU\%} = \frac{(utime_1 + stime_1) - (utime_0 + stime_0)}{\mathrm{CLK\_TCK} \times \Delta t_{\text{sec}}} \times 100$$
  `100%` が 1 CPU コアのフル稼働に相当します。
- **`gfxinfo`（Total frames / Janky% / 50th–99th percentile）**: 10 秒窓の描画フレーム数とフレーム予算（60Hz=16.6ms / 120Hz=8.3ms）超過率・パーセンタイル描画時間（ms）。

---

## 6. 目安超過時の追加最適化方針（v0.1.1 以降）

実機計測で **OVER** が出た場合は、スクリプト出力の Markdown テーブルを共有のうえ以下を実施します：

1. **② 光動作時の CPU > 4.0% または Graphics > 28 MB**:
   - [`HomeLightPhaseController.kt`](../app/src/main/kotlin/jp/featlis/madoiro/ui/light/HomeLightPhaseController.kt) に実装済みの `quantizePhase` を用い、120Hz 端末で位相更新を **30fps（33ms 刻み）または 20fps（50ms 刻み）** へ間引く（緩やかな 6.5〜16 秒周期のため視覚差なしで Draw 回数を 1/4〜1/6 削減）。
2. **④ ドロワー PSS > 135 MB**:
   - [`AppIconCache.kt`](../core/data/src/main/kotlin/jp/featlis/madoiro/data/icon/AppIconCache.kt) の上限を 8 MB → **6 MB**、[`AppIconLoader.kt`](../core/data/src/main/kotlin/jp/featlis/madoiro/data/icon/AppIconLoader.kt) の最大解像度上限を `144px` → **`128px`** へ引き下げて再計測。
3. **⑥ 往復後に `AppContexts > 1` または PSS 増分 > +15 MB**:
   - `dumpsys meminfo` の Objects 欄とリファレンス保持箇所を特定してリークを解消し再計測。
