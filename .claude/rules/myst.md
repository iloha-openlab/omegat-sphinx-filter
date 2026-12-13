---
paths:
  - "src/main/java/tokyo/northside/omegat/filters/sphinxpo/myst/**"
  - "src/test/java/tokyo/northside/omegat/filters/sphinxpo/myst/**"
---

# MyST（Markdown）解析部品（段階 6 で実装）

Sphinx プロジェクトには rST と MyST（myst-parser / myst-nb）の原稿が混在することがある。
最初の試行対象の LinkML ドキュメントは rST 62 ファイル、MyST 88 ファイルで、`myst_nb` を使っている。
MyST の原稿から生成された PO の msgid には Markdown の記法が入る。

## 構成

- `tokyo.northside.omegat.filters.sphinxpo.myst.MystInlineMarkupProtector implements InlineMarkupProtector`
- rST 部品と同じく **OmegaT のクラスを import しない**。`MarkupSpan` は rST 部品と共通のものを使う
  （共通の型は `tokyo.northside.omegat.filters.sphinxpo.markup` などの中立なパッケージに移してよい）。

## 対象とする記法

| 原文 | 扱い |
|---|---|
| `` `code` `` / ``` ``code`` ``` | 全体を保護（MyST ではインラインコード） |
| `` {role}`target` ``（訳さないロール） | 全体を保護（ロール一覧は rST と共通の設定を使う） |
| `` {ref}`Text <label>` `` | `{ref}` と `` `<label>` `` 部分は保護、Text は翻訳 |
| `[text](url)` / `[text](#anchor)` | `](url)` 部分は保護、text は翻訳 |
| `<https://…>`（autolink） | 全体を保護 |
| `**strong**` / `*em*` / `_em_` | 記号のみ保護（第2段階） |
| `{attrs}` の `{.class #id}`（`attrs_inline`） | 全体を保護 |
| `$math$`（dollarmath を有効にしている場合のみ） | 全体を保護 |

- 認識規則は CommonMark と MyST の仕様に従う。曖昧なときは保護しない。
- 実際の PO で記法を確認してから実装する。LinkML の PO（omegat-linkml-ja プロジェクト）から `](`、`{ref}`、`{class}` を含む msgid を
  抜き出すよう作者に依頼してよい。推測で記法を増やさない。

## CJK 境界

MyST のエントリーには `\ ` の補正を **適用しない**。CommonMark では `\ ` は有効なエスケープではなく、バックスラッシュがそのまま表示される。
インラインコードは日本語に接していても認識される。強調（`**`）は CommonMark の flanking 規則で日本語の前後で崩れることがあるが、
その対処は別途検討する（TODO として報告する）。
