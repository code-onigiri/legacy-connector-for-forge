# Configuration Reference / コンフィグ設定リファレンス

Configuration file / 設定ファイル: `config/legacyconnector.properties` (UTF-8, plain Java properties format, auto-generated on first launch / 初回起動時に自動生成).

---

## English

| Key | Type | Default | Description |
| --- | --- | --- | --- |
| `oreBackgrounds.enabled` | `boolean` | `true` | Replace old stone / netherrack / end stone behind legacy ore textures with modern block textures. |
| `oreBackgrounds.stone` | `string` | `stone` | Vanilla block texture name for overworld ores (or `"legacy"` to keep original). |
| `oreBackgrounds.netherrack` | `string` | `netherrack` | Vanilla block texture name for nether ores (or `"legacy"`). |
| `oreBackgrounds.endStone` | `string` | `end_stone` | Vanilla block texture name for end ores (or `"legacy"`). |
| `modernizeTextures` | `boolean` | `true` | Replace old vanilla art inside legacy mod textures with modern vanilla textures. |
| `textures.modernLeaves` | `boolean` | `true` | Rebuild recolored legacy leaf textures from modern vanilla leaves. |
| `textures.style` | `string` | `auto` | Texture style: `auto` (follows Programmer Art pack), `modern`, or `legacy`. |
| `deepLayer.enabled` | `boolean` | `true` | Run legacy world generators below `y=0` down to modern `y=-64`. |
| `deepLayer.mode` | `string` | `shifted` | Deep-layer generation mode: `shifted` (whole-vein pass) or `split` (two-pass split). |
| `deepLayer.spread` | `boolean` | `true` | In `shifted` mode, spread `y=0..63` ore veins across `-64..63`. |
| `deepLayer.spreadSteps` | `int` | `5` | Number of height steps (`2`–`9`) in spread mode. |
| `deepLayer.excludeGenerators` | `string` | *(empty)* | Comma-separated class name prefixes excluded from deep-layer generation. |
| `structures.locatable` | `boolean` | `true` | Record legacy in-place worldgen builds as modern structures for `/locate structure`. |
| `blocks.flattenSubtypes` | `boolean` | `true` | Flatten legacy metadata block subtypes into distinct modern blocks. |
| `oreDictionary.rawOresAsOres` | `boolean` | `true` | Treat modern raw ores (`raw_iron`, `raw_gold`, `raw_copper`) as ores in the 1.12.2 OreDictionary. |
| `oreDictionary.sameThings` | `boolean` | `false` | Merge plants/foods/wood with matching English names across mods via a shared tag. |
| `legacyEmulation.enabled` | `boolean` | `false` | Master toggle for legacy vanilla emulation (new chunks only; requires restart). |
| `legacyEmulation.noRawOres` | `boolean` | `true` | When emulation is enabled, ores drop themselves instead of raw materials. |
| `legacyEmulation.noDeepslate` | `boolean` | `true` | When emulation is enabled, generate stone instead of deepslate. |
| `legacyEmulation.noTuff` | `boolean` | `true` | When emulation is enabled, disable tuff blobs in worldgen. |
| `legacyEmulation.noCopper` | `boolean` | `true` | When emulation is enabled, disable vanilla copper generation/loot/recipes. |
| `dimensions.replacedEnd` | `boolean` | `true` | Allow legacy End-overhaul mods to generate the central End area. |
| `dimensions.ownWeather` | `boolean` | `true` | Give legacy mod dimensions independent rain/thunder cycles. |
| `dimensions.names` | `string` | `default` | Custom dimension ID mappings (`modid:dimId:name`), `default`, or `none`. |
| `biomes.names` | `string` | `default` | Custom biome name mappings (`default` or `none`). |
| `blocks.names` | `string` | `default` | Custom block/item name mappings (`default` or `none`). |
| `effects.names` | `string` | `default` | Custom potion/effect name mappings (`default` or `none`). |
| `combat.legacyArmor` | `boolean` | `true` | Apply 1.7.10 armor damage reduction rules to worn 1.7.10 armor pieces. |
| `items.modernCombat` | `boolean` | `true` | Use modern attack speeds and sword sweeps for 1.7.10 swords and tools. |
| `combat.legacyAttacks` | `boolean` | `true` | When `items.modernCombat=false`, remove the cooldown and sweep for legacy weapons. |
| `worldgen.deniedKinds` | `boolean` | `true` | Respect legacy population event vetoes for dungeons and ice. |
| `legacy.biomeClimate` | `boolean` | `true` | Apply legacy changes to vanilla biome temperature, rainfall and water color. |
| `legacy.deserializationFilter` | `string` | `enforce` | Restrict Java deserialization in legacy mods. `log` reports without blocking; `off` disables protection. |
| `worldgen.modernDimensionTerrain` | `string` | `false` | Modern noise terrain for legacy dimensions: `false`, `eligible`, or `true`. |
| `worldgen.dimensionRelief` | `string` | *(empty)* | Extra terrain relief per dimension (`dimId=blocks` or `default`). |

---

## 日本語

| キー | データ型 | デフォルト値 | 挙動・説明 |
| --- | --- | --- | --- |
| `oreBackgrounds.enabled` | `boolean` | `true` | レガシー鉱石テクスチャの背景（石・ネザーラック・エンドストーン）を現代版ブロックテクスチャに置換します。 |
| `oreBackgrounds.stone` | `string` | `stone` | オーバーワールド鉱石の背景ブロック名（`"legacy"` で元テクスチャを維持）。 |
| `oreBackgrounds.netherrack` | `string` | `netherrack` | ネザー鉱石の背景ブロック名（`"legacy"` で維持）。 |
| `oreBackgrounds.endStone` | `string` | `end_stone` | エンド鉱石の背景ブロック名（`"legacy"` で維持）。 |
| `modernizeTextures` | `boolean` | `true` | レガシーMODテクスチャに含まれる旧バニラ素材を現代版バニラテクスチャへ自動置換します。 |
| `textures.modernLeaves` | `boolean` | `true` | 旧バニラの葉の色替えテクスチャを現代版の葉テクスチャベースで再生成します。 |
| `textures.style` | `string` | `auto` | テクスチャスタイル（`auto`: Programmer Art 連動、`modern`: 現代風、`legacy`: 旧風）。 |
| `deepLayer.enabled` | `boolean` | `true` | `y=0` 未満の深層（`y=-64` まで）にもレガシーのワールド生成（鉱石・洞窟など）を実行します。 |
| `deepLayer.mode` | `string` | `shifted` | 深層生成方式（`shifted`: 鉱脈単位のシフト生成、`split`: 上下分割の2パス生成）。 |
| `deepLayer.spread` | `boolean` | `true` | `shifted` モード時に `y=0..63` の鉱脈を `-64..63` 全体へ分散配置します。 |
| `deepLayer.spreadSteps` | `int` | `5` | 分散モード時の高さ段階数（`2`〜`9`）。 |
| `deepLayer.excludeGenerators` | `string` | *(空)* | 深層生成から除外するジェネレータクラス名プレフィックス（カンマ区切り）。 |
| `structures.locatable` | `boolean` | `true` | レガシーワールド生成物を現代の構造物として記録し、`/locate structure` で検索可能にします。 |
| `blocks.flattenSubtypes` | `boolean` | `true` | レガシーのメタデータ派生ブロックを独立した現代ブロックとしてフラット化します。 |
| `oreDictionary.rawOresAsOres` | `boolean` | `true` | 現代の原石（鉄・金・銅の原石）を 1.12.2 鉱石辞書で鉱石として扱います。 |
| `oreDictionary.sameThings` | `boolean` | `false` | 英語名が一致する植物・食料・木材などをMOD間で共通タグ統合します。 |
| `legacyEmulation.enabled` | `boolean` | `false` | レガシー環境エミュレーションのマスタースイッチ（新規チャンクのみ・要再起動）。 |
| `legacyEmulation.noRawOres` | `boolean` | `true` | エミュレーション有効時、鉱石が原石ではなく鉱石ブロック自身をドロップします。 |
| `legacyEmulation.noDeepslate` | `boolean` | `true` | エミュレーション有効時、深層岩の代わりに通常石を生成します。 |
| `legacyEmulation.noTuff` | `boolean` | `true` | エミュレーション有効時、凝灰岩の塊を生成しないようにします。 |
| `legacyEmulation.noCopper` | `boolean` | `true` | エミュレーション有効時、バニラの銅の生成・ルート・レシピを無効化します。 |
| `dimensions.replacedEnd` | `boolean` | `true` | エンド改変系レガシーMODによるエンド中央エリア生成を有効にします。 |
| `dimensions.ownWeather` | `boolean` | `true` | レガシーMODのディメンションに独立した天候サイクルを持たせます。 |
| `dimensions.names` | `string` | `default` | ディメンションID名マッピング（`modid:dimId:name`、`default`、または `none`）。 |
| `biomes.names` | `string` | `default` | バイオーム名マッピング（`default` または `none`）。 |
| `blocks.names` | `string` | `default` | ブロック/アイテム名マッピング（`default` または `none`）。 |
| `effects.names` | `string` | `default` | ポーション効果名マッピング（`default` または `none`）。 |
| `combat.legacyArmor` | `boolean` | `true` | 1.7.10 防具装備時に 1.7.10 のダメージ軽減計算式を適用します。 |
| `items.modernCombat` | `boolean` | `true` | 1.7.10 の剣や道具に現行の攻撃速度と剣の範囲攻撃を適用します。 |
| `combat.legacyAttacks` | `boolean` | `true` | `items.modernCombat=false` のとき、旧武器の攻撃クールダウンと範囲攻撃を無効化します。 |
| `worldgen.deniedKinds` | `boolean` | `true` | 旧MODが生成イベントで禁止したダンジョンと氷の生成を止めます。 |
| `legacy.biomeClimate` | `boolean` | `true` | 旧MODによるバニラバイオームの気温、降水量、水の色の変更を反映します。 |
| `legacy.deserializationFilter` | `string` | `enforce` | 旧MODのJavaデシリアライズを制限します。`log` は記録のみ、`off` は保護を無効にします。 |
| `worldgen.modernDimensionTerrain` | `string` | `false` | レガシーディメンションへの現代ノイズ地形適用（`false` / `eligible` / `true`）。 |
| `worldgen.dimensionRelief` | `string` | *(空)* | ディメンション別の追加起伏量（`dimId=blocks` または `default`）。 |
