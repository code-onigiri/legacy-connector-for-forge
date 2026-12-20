# Changelog / 変更履歴

## 0.6.0-forge1.20.1-0.1.0-alpha

### English
- **Initial Forge 1.20.1 Port** based on upstream Legacy Connector `0.6.0` (NeoForge 1.21.1).
- Preserved the 1.7.10 (incl. 1.7.2) and 1.12.2 (incl. 1.11.2) mod discovery, bytecode translation, ASM rewriting, and resource conversion pipeline (`:loader`).
- Rebuilt the runtime host layer for **Minecraft 1.20.1 Forge 47.4.10**:
  - Ported `LegacyModLocator` (`IModLocator`) and runtime resource embedding to Forge 1.20.1 ModLauncher / JarJar-free single JAR packaging.
  - Migrated `ItemStack`, potion/brewing, enchantment, and written-book bridges from 1.21 DataComponents to 1.20.1 `CompoundTag` NBT.
  - Rebuilt block, item, fluid, entity, and worldgen host adapters for 1.20.1 Forge APIs.
  - Migrated networking from NeoForge `CustomPacketPayload` to Forge `SimpleChannel` (`legacyconnector:legacy`).
  - Migrated chunk loading to `ForgeChunkManager` and capabilities to `ForgeCapabilities` / `AttachCapabilitiesEvent`.
  - Updated Mixins and Access Transformers for 1.20.1 targets and signatures.
  - Kept all optional mod integrations (JEI, EMI, Jade, Curios, Patchouli, CraftTweaker, KubeJS, TerraBlender, Pehkui) strictly optional (`compileOnly` / `mandatory = false`).
- Added bilingual English (`en_us.json`) and Japanese (`ja_jp.json`) localization and documentation (`README.md`, `CHANGELOG.md`, `CONFIG.md`).
- Built with Java 25 toolchain emitting Java 17 compatible bytecode (`options.release = 17`).

### 日本語
- 上流 Legacy Connector `0.6.0`（NeoForge 1.21.1）をベースとした **Minecraft 1.20.1 Forge 初回移植版** を作成。
- 1.7.10（1.7.2含む）および 1.12.2（1.11.2含む）のMOD検出・バイトコード変換・ASM書き換え・リソース変換パイプライン（`:loader`）を維持・移植。
- **Minecraft 1.20.1 Forge 47.4.10** 向けにランタイムホスト層を再構築：
  - `LegacyModLocator`（`IModLocator`）および単一JARリソース埋め込み構成を Forge 1.20.1 ModLauncher 向けに移植。
  - `ItemStack`・ポーション/醸造・エンチャント・記入済みの本ブリッジを 1.21 DataComponents から 1.20.1 `CompoundTag`（NBT）方式へ移行。
  - ブロック・アイテム・液体・エンティティ・ワールド生成ホストのアダプタを 1.20.1 Forge API 向けに再構築。
  - ネットワーク層を NeoForge `CustomPacketPayload` から Forge `SimpleChannel`（`legacyconnector:legacy`）へ移行。
  - チャンクローダーを `ForgeChunkManager` へ、Capability 層を `ForgeCapabilities` / `AttachCapabilitiesEvent` へ移行。
  - Mixin および Access Transformer のターゲット・シグネチャを 1.20.1 向けに更新。
  - オプションMOD連携（JEI / EMI / Jade / Curios / Patchouli / CraftTweaker / KubeJS / TerraBlender / Pehkui）をすべて任意依存（`compileOnly` / `mandatory = false`）として構成。
- 英語（`en_us.json`）・日本語（`ja_jp.json`）のローカライズおよびドキュメント（`README.md`、`CHANGELOG.md`、`CONFIG.md`）を追加。
- Java 25 ツールチェーンでビルドしつつ、Java 17 互換バイトコード（`options.release = 17`）を出力する構成を採用。
