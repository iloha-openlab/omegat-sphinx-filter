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

- 出典が明確なものだけを入れる。迷ったら、自作の短い rST から `sphinx-build -b gettext` で作った PO を使う。

## 必須のテスト

1. `inlineMarkup=none` で本体 PoFilter と同じ抽出・同じ書き出し（回帰）
2. 各マークアップ種別の抽出（`RstInlineMarkupProtector` の単体テスト。境界条件・エスケープ・認識しない例を含む）
3. 原文そのままを訳文にしたとき、書き出し結果が原文と一致する（ラウンドトリップ）
4. 保護部分がタグ検証の対象になること

## Transifex 往復のテスト（一括下訳の用途で必須）

5. 未翻訳のエントリーは `msgstr ""` のまま書き出される（原文で埋めない）
6. 既存の `msgstr`（Transifex で訳済みのもの）は既存の訳として取り込まれ、変更しなければそのまま書き出される
7. msgctxt、コメント、フラグ、複数形など訳以外の部分に差分が出ない
8. 機械翻訳を想定し、タグが欠けた・順序が変わった・重複した訳文がタグ検証で検出される

`#, fuzzy` を付けたときの Transifex 側の扱いは未確認。フラグを付け外しする機能は、作者が挙動を確認するまで実装しない（TODO として報告する）。

- テストは実装より先に書く。
- JUnit 4（testFixtures が `junit:junit:4.13.2` を提供）。
