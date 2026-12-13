---
paths:
  - "src/test/**"
  - "src/testFixtures/**"
---

# テスト

## testFixtures

- テスト補助クラスは `src/testFixtures/java/`（`java-test-fixtures`）にある。
  `TestFilterBase`、`TestCore`、各種 Stub などはテンプレート同梱。`org.omegat.*` パッケージのままにし、改変しない。
- プロジェクト固有の補助クラスが必要なら `src/testFixtures/java/tokyo/northside/...` に追加する。
- testFixtures からは `testFixturesImplementation.extendsFrom(omegat)` で OmegaT 本体が見えている。

## テストデータ

`src/test/resources/test/data/filters/sphinxpo/` に置く。

- 本体の PO テストデータ（回帰用）
- Sphinx 生成の PO サンプル（QGIS-Documentation の ja PO から小さく切り出したものなど）。出典とライセンスを README か同じ場所に書く。

## 必須のテスト

1. `inlineMarkup=none` で本体 PoFilter と同じ抽出・同じ書き出し（回帰）
2. 各マークアップ種別の抽出（`RstInlineMarkupProtector` の単体テスト。境界条件・エスケープ・認識しない例を含む）
3. 原文そのままを訳文にしたとき、書き出し結果が原文と一致する（ラウンドトリップ）
4. 保護部分がタグ検証の対象になること

- テストは実装より先に書く。
- JUnit 4（testFixtures が `junit:junit:4.13.2` を提供）。
