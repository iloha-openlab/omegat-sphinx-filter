---
paths:
  - "src/main/java/tokyo/northside/omegat/filters/sphinxpo/check/**"
  - "src/main/java/tokyo/northside/omegat/filters/sphinxpo/issues/**"
  - "src/test/java/tokyo/northside/omegat/filters/sphinxpo/check/**"
  - "src/test/java/tokyo/northside/omegat/filters/sphinxpo/issues/**"
---

# 問題の確認（Issues）への独自チェック（段階 7）

## 目的

過去に内蔵 PO フィルターなどで翻訳した訳を含め、rST / MyST のマークアップが壊れた訳を **検出する**。
フィルターを置き換えるだけでは、過去の訳は TM から再利用されて訳し直されないため、検出の仕組みを別に持つ。
修正はしない（読むだけ）。

## 構成

- **判定ロジック（OmegaT 非依存）**: `tokyo.northside.omegat.filters.sphinxpo.check`
  - 例: `MarkupConsistencyChecker.check(String source, String target, Syntax syntax) → List<Finding>`
  - rST / MyST 解析部品（`InlineMarkupProtector`）を原文と訳文の両方に使い、結果を突き合わせる。
  - 将来、コマンドラインのチェッカーやサブコマンドから同じロジックを呼ぶため、OmegaT のクラスを import しない。
- **OmegaT への入口（薄いアダプター）**: `tokyo.northside.omegat.filters.sphinxpo.issues`
  - `org.omegat.gui.issues.IIssueProvider` を実装する（`getIssues(SourceTextEntry, TMXEntry)`、`getId()`、`getName()`）。
  - 検出結果は `IIssue`（`getIcon`、`getTypeName`、`getSegmentNumber`、`getDescription`、`getDetailComponent`）で返す。
  - `SphinxPoFilterPlugin.loadPlugins()` で `IssueProviders.addIssueProvider(...)` により登録する（本体の `LanguageToolWrapper` と同じ方式）。
  - この入口に限り、`IIssueProvider`、`IIssue`、`IssueProviders`、`SourceTextEntry`、`TMXEntry` の使用を認める。

## 適用範囲

- **フィルターに依存しない。** 内蔵 PO フィルターで読み込んだプロジェクトでも動くこと。
- 対象は PO ファイル由来のセグメントだけ。それ以外のファイル形式は何も返さない。
- 記法（rST / MyST）の判定は、セグメントに付いている情報（PO の参照コメントなど）から行う。
  v6.1.1 の `SourceTextEntry` で参照コメントがどこから取れるかは、実装前にソースで確認して報告する。
  判定できない場合は rST として扱う（チェックの既定値。フィルターの「保護しない」とは扱いが異なる点に注意）。
- 訳が未入力のセグメントは対象外。

## チェック項目

| ID | 内容 | 対象 |
|---|---|---|
| `MISSING_MARKUP` | 原文で保護すべき部分（``` ``literal`` ```、`|subst|`、訳さないロールなど）が訳文にない、または変わっている | rST / MyST |
| `UNRECOGNIZED_MARKUP` | 訳文に記号はあるが、認識規則上マークアップとして認識されない（主に CJK 境界） | rST のみ |
| `TARGET_ONLY_SYNTAX` | 訳文だけにある不正な記法（数の合わないバッククォート、閉じていないロールなど） | rST / MyST |
| `TRANSLATED_TARGET` | `:ref:`、`:doc:` などのラベルや参照先が訳されている | rST / MyST |

- **タグ検証との重複を避ける:** セグメントの `ProtectedPart` にすでに含まれている部分（このプラグインのフィルターで読み込んだ場合）は、
  `MISSING_MARKUP` で報告しない。タグ検証に任せる。
- 各項目は説明文に、問題の箇所（原文・訳文の該当部分）を含める。
- メッセージはプラグインの `Bundle.properties` / `Bundle_ja.properties` に置く。

## テスト

- 判定ロジックの単体テストを厚くする（各項目について、検出する例・しない例）。
- 誤検出を避ける例を必ず入れる: 訳文で語順が変わってマークアップの位置が移動しただけのもの、
  訳文で `\ ` を正しく補っているもの、MyST のインラインコードが日本語に接しているもの。
- アダプターは、内蔵 PO フィルター相当の入力（`ProtectedPart` なし）と、本プラグインのフィルターの入力（あり）の両方で確認する。

## 範囲外（段階 7 ではやらない）

- 自動修正。
- コマンドラインからの実行。v6.1.1 のコンソールモードでは `IIssueProvider` は呼ばれない。
  調査結果は OmegaT Development プロジェクトのドキュメントに記録済み。
