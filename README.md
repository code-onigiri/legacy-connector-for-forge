# Legacy Connector For Forge / Legacy Connector For Forge（Minecraft 1.20.1 Forge移植版）

## Table of Contents / 目次
- [English](#english)
- [日本語](#日本語)

---

## English

### Overview
**Legacy Connector For Forge** is a Minecraft **1.20.1 (Minecraft Forge)** port of [Legacy Connector](https://github.com/KyleBeep/Legacy-Connector) (originally built for NeoForge 1.21.1).

It preserves the **1.7.10** (including 1.7.2) and **1.12.2** (including 1.11.2) mod inspection, bytecode translation, and resource conversion pipeline (`:loader`), while rebuilding the runtime host layer for **Forge 1.20.1** (`LegacyModLocator`, `@Mod` entrypoints, NBT-based `ItemStack` bridges, Forge Capabilities, `SimpleChannel` networking, Forge chunk loading, resource/data packs, and Mixins).

### Features
- **1.7.10 & 1.12.2 Mod Loading on Forge 1.20.1:** Drop legacy Forge 1.7.10 / 1.12.2 mod JARs into `mods/` and let Legacy Connector translate their bytecode and resources automatically at launch.
- **Zero Mandatory Dependencies:** Runs standalone on Minecraft 1.20.1 Forge (`47.4.10+`). Optional bridges for JEI, EMI, Jade, Curios, Patchouli, CraftTweaker, KubeJS, TerraBlender, and Pehkui activate automatically only when those mods are installed.
- **Native 1.20.1 Forge Integration:**
  - Direct `CompoundTag` ItemStack bridging (without 1.21 DataComponent overhead).
  - `ForgeCapabilities` (`ITEM_HANDLER`, `FLUID_HANDLER`, `ENERGY`) bridged to 1.7.10 / 1.12.2 tile entities and items.
  - `SimpleChannel` networking (`legacyconnector:legacy`) for legacy packets, script tooltips, and light rechecks.
  - `ForgeChunkManager` integration for legacy chunk loaders.
  - Bilingual (`en_us` / `ja_jp`) localization and resource-pack-friendly assets.
- **License:** MIT License.

### Installation
1. Install **Minecraft 1.20.1** with **Minecraft Forge 47.4.10** (or newer 1.20.1 Forge) and **Java 17+**.
2. Place `legacyconnector-for-forge-<version>.jar` into your `mods/` folder.
3. Place your supported **1.7.10** or **1.12.2** Forge mod JARs into a version folder inside `mods/`: `mods/1.7.10/` or `mods/1.12.2/`. Forge opens every JAR directly in `mods/` before Legacy Connector runs, and some legacy JARs stop the game there (for example a JAR that declares `Multi-Release: true` without `META-INF/versions/`, such as sparkNH in GT New Horizons).
4. Launch Minecraft. Configuration is generated at `config/legacyconnector.properties` (see [CONFIG.md](CONFIG.md)).

---

## 日本語

### 概要
**Legacy Connector For Forge** は、NeoForge 1.21.1 向けに開発された [Legacy Connector](https://github.com/KyleBeep/Legacy-Connector) を **Minecraft 1.20.1 (Minecraft Forge)** 向けに移植したMODです。

**1.7.10**（1.7.2含む）および **1.12.2**（1.11.2含む）のMOD解析・バイトコード変換・リソース変換ロジック（`:loader`）を維持しつつ、変換後のMODを実行するランタイムホスト層（`LegacyModLocator`、`@Mod` エントリポイント、NBTベースの `ItemStack` ブリッジ、Forge Capabilities、`SimpleChannel` ネットワーク、チャンクローダー、リソース/データパック、Mixin）を **Forge 1.20.1** 向けに再構築しています。

### 主な特徴
- **Forge 1.20.1 上で 1.7.10 / 1.12.2 MOD を動作:** 対象のレガシーMODのJARを `mods/` フォルダに入れるだけで、起動時に自動でバイトコードおよびリソースを変換して読み込みます。
- **必須外部MOD依存なし:** Minecraft 1.20.1 Forge (`47.4.10` 以降) 単体で動作します。JEI / EMI / Jade / Curios / Patchouli / CraftTweaker / KubeJS / TerraBlender / Pehkui などの連携機能は、該当MODが導入されている場合のみ自動で有効になります。
- **Forge 1.20.1 ネイティブ統合:**
  - 1.20.1 ネイティブの `CompoundTag` による `ItemStack` ブリッジ。
  - `ForgeCapabilities`（アイテム・液体・エネルギー）と 1.7.10 / 1.12.2 タイルエンティティ・アイテムの相互連携。
  - `SimpleChannel`（`legacyconnector:legacy`）によるレガシーパケット・ツールチップ同期・光源再計算。
  - `ForgeChunkManager` によるレガシーチャンクローダー対応。
  - 日本語・英語（`ja_jp` / `en_us`）のバイリンガル対応およびリソースパック上書き対応。
- **ライセンス:** MIT License。

### 導入方法
1. **Minecraft 1.20.1** に **Minecraft Forge 47.4.10**（またはそれ以降の 1.20.1 対応版）および **Java 17 以上** を導入します。
2. `legacyconnector-for-forge-<version>.jar` を `mods/` フォルダに配置します。
3. 動作させたい **1.7.10** または **1.12.2** 向け Forge MOD の JAR ファイルを、`mods/` の中のバージョン別フォルダ (`mods/1.7.10/` または `mods/1.12.2/`) に配置します。`mods/` の直下に置いた JAR は Legacy Connector が動く前に Forge が開くため、レガシー MOD の JAR によってはそこで起動が止まります (GT New Horizons の sparkNH のように、`Multi-Release: true` を宣言しながら `META-INF/versions/` を持たない JAR など)。
4. Minecraft を起動します。初回起動時に `config/legacyconnector.properties` が生成されます（詳細は [CONFIG.md](CONFIG.md) を参照してください）。
