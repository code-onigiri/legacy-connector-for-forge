# Legacy Connector For Forge 1.20.1 移植レビュー・検証計画

対象：`0.6.0-forge1.20.1-0.2.9-alpha`（Forge 47.4.10）。比較対象は直下の `Legacy-Connector/` にある本家（NeoForge 1.21.1）。

**最初の目標は、本家のテスト用MODを使い、配布JARで旧MODの登録からワールド再読み込みまでを繰り返し検証できるようにすること。** 起動に成功しても、機械の中身が消える、接続設定が反映されないといった問題は残り得る。

以下はソースと変更履歴の静的調査に基づく。ビルド、ゲーム起動、実MODでの再現確認は未実施。検証候補は動作確認済みMODの一覧ではない。

## 移植の現状

本家の旧MOD解析・変換処理を活用し、変換後のMODが接するMinecraftとForgeの機能を1.20.1向けに置き換える方針は妥当。特に、旧MOD単体の動作と現代MODとの相互運用を分けて評価したい。

| 領域 | 確認できた実装 | 次に確認すること |
| --- | --- | --- |
| 旧MODの検出・変換 | `:loader` が旧JARを解析し、クラスやリソースを変換。1.7.10系・1.12.2系のサンプルJARを使うテストがある | 実際に配布された難読化JARと前提MODの組み合わせ |
| 実行環境 | 開発用JDKは25、出力はJava 17向け。`bundleJar` でローダーとランタイムを一つにまとめる | 開発環境にない依存関係の不足を見つけるため、Java 17の独立したForge環境で起動 |
| 登録・保存 | 旧MODの初期化、Forgeへの登録、NBTを使ったアイテム変換 | 登録順、メタデータ違いの区別、保存後の復元 |
| 工業MOD連携 | 1.12.2のRF・FEと現代のForge Energyを双方向に接続する処理 | 個体別の面設定、再接続、転送前後の収支 |
| 描画・Mixin | [変更履歴](CHANGELOG.md)に477個のMixinの監査、GUI・シェーダー修正の記録がある | 実際のGUI、特殊描画、他MODとの併用。監査件数は動作確認件数ではない |

## 優先して検証する箇所

### 1. レジストリの登録順と再ロック

[LegacyLifecycle.java](src/main/java/dev/modding/legacyconnector/core/LegacyLifecycle.java#L103) は `GLOBAL_LOOT_MODIFIER_SERIALIZERS` の登録イベントで旧MODの初期化を始める。本家の `LegacyLifecycle.onRegister` は `GameData.getRegistrationOrder()` から最後の登録先を取得しており、開始条件が異なる。

移植版では既にロックされたForgeレジストリを一時解除する。`runLoading()` の例外には `finally` で対応しているが、解除処理と直後の `SafeLog.repairAfter()` はその保護範囲の外にある。また、旧MODが空かどうかの判定は解除後に行われる。

- **検証条件：** 旧MODなし、テストMODのみ、独自レジストリを追加する現代MODとの併用でイベント順とロック状態を記録する。解除途中の例外経路も確認する。
- **合格条件：** 旧MODの初期化が重複せず、ブロック・アイテム・機械が登録される。処理の成否にかかわらず、一時解除したレジストリは元の状態に戻る。

### 2. 同じ種類の蓄電器で接続判定が共有される

[ModernEnergy1122.offers](src/main/java/dev/modding/legacyconnector/v1_12_2/bridge/ModernEnergy1122.java#L26) はエネルギー接続の有無を `BlockEntityType` ごとにキャッシュする。[TileViews1122](src/main/java/dev/modding/legacyconnector/v1_12_2/bridge/TileViews1122.java#L96) は、インベントリや液体などの経路に該当しない機械で、この判定を使って旧MOD向けの接続先を作る。

1. エネルギーだけを公開する同型の蓄電器A・Bを用意する。Aは全方向と方向指定なしの問い合わせで接続不可、Bは一面のみ入力可にする。
2. 1.12.2側からA、Bの順に問い合わせ、Bの入力面に送電する。新しいプロセスで順番を逆にして比較する。
3. 設置したまま入力面を変更し、再接続とチャンク再読み込みを試す。

**合格条件：** 最初に調べた個体に関係なく、現在の設定で許可した面だけが受電する。

### 3. RFアイテムと機械で転送量の扱いが異なる

[EnergyBridge1122](src/main/java/dev/modding/legacyconnector/v1_12_2/bridge/EnergyBridge1122.java#L62) の機械側は [clampTransfer](src/main/java/dev/modding/legacyconnector/api/internal/BuiltinAdapters.java#L119) で返却値を `0～要求量` に制限する。アイテム側の `receiveEnergy` と `extractEnergy` は負数だけを補正する。旧MODが要求量を超える値を報告した場合に差が出る。

**検証例：** 100 FEの要求に対して旧APIが `-1`、`40`、`150` を返す場合、外部への報告値はそれぞれ `0`、`40`、`100` が期待値。受電・放電の両方で確認する。返却値の補正だけでは実際の残量は保証できないため、転送前後の両者の残量と、`simulate=true` で状態が変化しないことも確認する。

### 4. 対応バージョンの宣言

[README](README.md) はMinecraft 1.20.1・Forge 47.4.10以降を案内している。一方、[gradle.properties](gradle.properties#L7) のMinecraft範囲は `[1.20.1,1.21)`、Forge範囲は `[47,)` で、[mods.toml](src/main/resources/META-INF/mods.toml) に反映される。配布前にサポート対象を決め、導入案内と実際の制約を一致させる。

## 最初の共同作業：テスト用MODの移植

本家の `Legacy-Connector/testmods/` には、1.7.10のAPIで鉱石、機械、TileEntity、鉱石辞書、レシピ、通信、ワールド生成を扱う `LegacyTestMod` がある。移植版の [settings.gradle](settings.gradle) は直下に `testmods/build.gradle` がある場合だけ取り込むため、本家を置いただけでは有効にならない。

- [ ] 本家の `testmods` を移植版の `:loader` でビルドできるようにする。特に `Reobfuscator` のパッケージ名と実行JDKを合わせる。
- [ ] [build.gradle](build.gradle) の `installTestMods` は `run/mods` に配置する一方、`serverTest` の作業先は `run-servertest`。専用サーバーが実際にテストJARを読み込むよう配置先を合わせる。
- [ ] テストMODの `SelfTest.run` と、移植版の [SilentFailureChecks](src/main/java/dev/modding/legacyconnector/core/SilentFailureChecks.java#L41) の両方が実行されたことをログで確認する。後者は既定では失敗をログに記録するだけなので、正常終了だけで合格としない。
- [ ] Java 17・Forge 47.4.10の別環境に配布JARとテストMODを導入する。機械を設置し、状態を記録して保存・再起動し、復元結果を比較する。
- [ ] 1.12.2系は別に検証する。1.7.10のテスト成功を1.12.2の互換性の根拠にしない。

## 実MODでの検証順

| 順番 | 候補 | 合格条件の例 |
| --- | --- | --- |
| 1 | Iron Chests、Storage Drawers | GUIで移動したアイテムの種類・個数・NBTが再起動後も一致する |
| 2 | Actually Additions、Thermal Expansion | 電力と材料を消費して加工が完了し、専用サーバーとクライアントの表示が一致する |
| 3 | BuildCraft、1.20.1側の輸送機器 | 搬入禁止面を守り、満杯時や再接続時にアイテム・液体が消失、複製しない |
| 4 | IndustrialCraft 2、Forestry、Thaumcraft 4 / 6、GregTech系 | 独自電力、マルチブロック、研究、特殊描画などをMOD別に切り分ける |

各候補は対象世代と前提MODを固定し、まず単体、次に現代MODと併用して確認する。結果には配布JARの版、Java・Forge・MODの版、クライアント／専用サーバーの別、再現手順、期待値、実測値、ログを添える。

## 分担案

- **協力者：** 進行中のローダー移植、起動時の問題、Forge固有処理の修正。
- **こちら：** 本家との差分整理、テスト用MODの移植、工業MODの相互運用と保存・復元の検証。
- **共同：** レジストリ、通信、Mixinなど複数のMODに影響する変更。個別MODの例外処理を増やす前に、共通の変換処理や旧API互換層で再現するかを確認する。

本家との差分はパッケージ名の変更を除いて比較し、意図的な対応範囲の違い、Forge固有の置き換え、未移植、原因未確認に分類する。本家の更新を取り込む際にも、同じテスト条件で変更前後を比較する。
