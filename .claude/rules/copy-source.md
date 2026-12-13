---
paths:
  - "src/main/java/tokyo/northside/omegat/filters/sphinxpo/*.java"
  - "src/main/java/tokyo/northside/omegat/filters/sphinxpo/*.form"
  - "src/main/resources/tokyo/northside/omegat/filters/sphinxpo/**"
  - "src/test/java/tokyo/northside/omegat/filters/sphinxpo/SphinxPoFilterTest.java"
---

# OmegaT 本体からのコピー

## コピー元

OmegaT **v6.1.1** タグ（commit `9a3f591191cf450c60d8312650a039c3aae06c67`）:

- `src/org/omegat/filters2/po/PoFilter.java` → `SphinxPoFilter.java`
- `src/org/omegat/filters2/po/PoOptionsDialog.java` / `PoOptionsDialog.form` → `SphinxPoOptionsDialog.*`
- `test/src/org/omegat/filters/POFilterTest.java` → `SphinxPoFilterTest.java`
- `test/data/filters/po/*`（必要なもの）→ `src/test/resources/test/data/filters/sphinxpo/`

取得は一時ディレクトリで `git clone --depth 1 --branch v6.1.1 https://github.com/omegat-org/omegat` を使い、
このリポジトリには入れない。

## コピーの規則

- **最初のコミットは無変更のコピー**（パッケージ名・クラス名・リソースキーの置き換えだけ）。整形と機能追加は別のコミットにする。
  本体との差分を読めるようにするため。
- spotless の整形対象からコピー由来のファイルを外す必要があれば、理由をコメントに残す。
- 先頭の GPLv3 著作権表示は **そのまま残し**、コピー元のタグ・コミットと変更点の概要を追記する。

## リソースキー

本体内部の `OStrings.getString(...)` は使わず、プラグインの `ResourceBundle` に移す。

- `src/main/resources/tokyo/northside/omegat/filters/sphinxpo/Bundle.properties`
- `Bundle_ja.properties`（本体の `Bundle_ja.properties` の訳を使ってよい）

使っているキー:
POFILTER_EXCEPTION, POFILTER_EXTRACTED_COMMENTS, POFILTER_FILTER_NAME, POFILTER_INVALID_FORMAT,
POFILTER_PLURAL_FORM_COMMENT, POFILTER_REFERENCES, POFILTER_SINGULAR_COMMENT, POFILTER_TRANSLATOR_COMMENTS,
POFILTER_ALLOW_BLANK, POFILTER_ALLOW_BLANK_SEGMENT, POFILTER_AUTO_FILL_IN_PLURAL_STATEMENT, POFILTER_FORMAT_LABEL,
POFILTER_FORMAT_MONOLINGUAL, POFILTER_FORMAT_STANDARD, POFILTER_OPTIONS_TITLE, POFILTER_SKIP_HEADER, BUTTON_OK, BUTTON_CANCEL

## 使ってよい本体 API

`AbstractFilter`, `FilterContext`, `Instance`, `TranslationException`, `ProtectedPart`, `SegmentProperties`,
`TagUtil`, `PatternConsts`, `StringUtil`, `Language`, `Log`, `Core`。これ以外の内部クラスへの依存は増やさない。

## 本体の修正の取り込み

本フィルターは独立したプラグインとして保守するので、コピー元の PoFilter / PoOptionsDialog に本体で入った修正は自動では入らない。

- OmegaT の新しいリリースが出たら、`v6.1.1` からそのリリースまでの `src/org/omegat/filters2/po/` の差分を確認する
  （一時ディレクトリに clone して `git log v6.1.1..<tag> -- src/org/omegat/filters2/po/` と `git diff`）。
- 取り込む修正は、機能追加と分けて 1 修正 1 コミットにし、コミットメッセージに本体の commit を書く。
  先頭の著作権表示の「Changes:」にも追記する。
- 取り込んだら `SphinxPoFilterCompatibilityTest`（`inlineMarkup=none` で本体と同じ出力）を、その版の本体と比べて通す。
- 対応する OmegaT の最低版（6.1.1）を上げるときは、`build.gradle.kts` の `omegat { version }`、
  `SphinxPoFilterPlugin` の版の確認、README の「Requirements」をそろえて変える。

## 互換性

- 既存オプションのキー（`disallowBlank`, `allowEditingBlankSegment`, `skipHeader`, `autoFillInPluralStatement`, `monolingualFormat`）と挙動は変えない。
- **rST 機能を無効にしたとき、出力は本体 PoFilter と完全に同じ**であること。差が出た箇所は報告する。
