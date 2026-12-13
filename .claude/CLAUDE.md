# CLAUDE.md — OmegaT Sphinx PO filter plugin

## このリポジトリの目的

Sphinx（`sphinx-build -b gettext` / sphinx-intl）が生成する PO ファイルを OmegaT で翻訳するときに、
msgid 内の reStructuredText（rST）と MyST（Markdown）のインラインマークアップを保護するファイルフィルター・プラグイン。

- 主な利用場面: QGIS-Documentation の日本語翻訳。QGIS は Transifex で翻訳しており、OmegaT は
  `tx pull` した PO を TM・用語集・機械翻訳で一括下訳し、`tx push` で戻すために使う（最初の利用者はリポジトリの作者）。
  したがって **書き出した PO が Transifex にそのまま戻せること** と **一括処理でタグやマークアップが壊れないこと** を最優先する。
- 最初の試行対象は LinkML ドキュメントの日本語訳（rST と MyST が混在）。そのため MyST 由来のエントリーにも対応する。
- **独立したサードパーティ・プラグイン**として開発・配布する。OmegaT 本体への取り込みは目指さない（2026-12-13 に作者が決定）。
  理由: 二つの記法（docutils と CommonMark/markdown-it）の解析器と Sphinx 固有の処理を合わせると規模が大きく、
  用途も Sphinx 文書の翻訳に限られるため、本体の PO フィルターのオプションとしては保守の負担に見合わない。
  独立したプラグインなら、実データで見つかった問題を OmegaT のリリースを待たずに直して出せる。
- 記法の解析部品（`markup`・`rst`・`myst`）は OmegaT に依存しない部品として作る。OmegaT なしで単体テストでき、
  フィルターとの境界がはっきりするため。

## 前提となる OmegaT 本体の挙動（調査済み・変えないこと）

- 本体の `org.omegat.filters2.po.PoFilter` は `Plugins.properties`（OmegaT.jar 側）で登録される中核クラス。
  `modules/` / `plugins/` の jar 間で行われる `Plugin-Name` + `Plugin-Version` による新版優先の比較には参加しない。
- `MainClassLoader` は親優先の `URLClassLoader`。同じ FQCN をプラグインに入れても本体のクラスが使われる。
- したがって **同じクラス名での上書きはしない**。別 FQCN の独立したフィルターとして実装する。
- 新しいフィルターは filters 一覧の末尾に追加され、`FilterMaster.lookupFilter` は先頭から最初に一致したものを使う。
  利用者はプロジェクトのファイルフィルター設定で内蔵「PO ファイル」を無効にして本フィルターを使う。README にこの手順を書くこと。
- **本体のPoFilterを継承しない。** フィルターは将来、外部化されたりプラグイン化されたりする可能性があり、継承関係は安定しないため。
  本体の PoFilter / PoOptionsDialog は **コピー** して取り込む。コピー元に本体で入った修正の取り込みは `rules/copy-source.md` に従う。

## 名前

- Java パッケージ: `tokyo.northside.omegat.filters.sphinxpo`
- フィルタークラス: `tokyo.northside.omegat.filters.sphinxpo.SphinxPoFilter`
- プラグイン初期化クラス: `tokyo.northside.omegat.filters.sphinxpo.SphinxPoFilterPlugin`
  （`loadPlugins()` / `unloadPlugins()` を持ち、`Core.registerFilterClass(SphinxPoFilter.class)` を呼ぶ。
  初期化クラスの import は `Core` 程度に絞り、バージョン不適合時は `Core.pluginLoadingError` を出す）
- 共通部品: `tokyo.northside.omegat.filters.sphinxpo.markup` パッケージ（`InlineMarkupProtector`、`MarkupSpan`、`RoleSet`、記法の判定 `MarkupSyntax`。OmegaT に依存しない）
- rST 部品: `tokyo.northside.omegat.filters.sphinxpo.rst` パッケージ（OmegaT に依存しない）
- MyST 部品: `tokyo.northside.omegat.filters.sphinxpo.myst` パッケージ（OmegaT に依存しない）
- チェックの判定ロジック: `tokyo.northside.omegat.filters.sphinxpo.check` パッケージ（OmegaT に依存しない）
- 問題の確認への入口: `tokyo.northside.omegat.filters.sphinxpo.issues` パッケージ
- `getFileFormatName()` は内蔵と区別できる名前にする（例: 「PO files (Sphinx / reStructuredText)」）
- `Plugin-Category: filter`

## 詳細ルール（`.claude/rules/`）

対象のファイルを扱うときに自動で読み込まれる。新しいファイルを作る前に、該当するルールを Read で読むこと。

| ファイル | 内容 | 対象 |
|---|---|---|
| `rules/build.md` | テンプレート由来の設定、依存の版、初期整備 | Gradle 設定、CI、CHANGELOG |
| `rules/copy-source.md` | OmegaT v6.1.1 からのコピー手順、リソースキー、使ってよい API | フィルター本体・ダイアログ・リソース |
| `rules/rst-protector.md` | rST 解析部品の設計と対象マークアップ | `rst` パッケージ |
| `rules/myst.md` | MyST 解析部品の設計と対象記法 | `myst` パッケージ |
| `rules/filter-integration.md` | 記法の判定、OmegaT への渡し方、オプション | フィルター本体・ダイアログ |
| `rules/cjk-boundary.md` | CJK 境界の `\ ` 補正 | `rst` パッケージ・フィルター本体 |
| `rules/issue-checks.md` | 問題の確認（Issues）への独自チェック | `check`・`issues` パッケージ |
| `rules/testing.md` | テスト方針、testFixtures、テストデータ | `src/test`、`src/testFixtures` |

## ビルド

```
./gradlew build          # コンパイル + テスト + spotless チェック
./gradlew test
./gradlew spotlessApply  # 整形
./gradlew distZip        # build/distributions/*.zip
```

Gradle 自体は JDK 17 で動かし（spotless 8 系の要件）、コンパイルは toolchain の Java 11 で行う。

## 作業ルール

- 変更は小さい単位でコミットする。コミットメッセージは英語で、Conventional Commits 風にする（`feat:`, `fix:`, `test:`, `build:`, `docs:`）。
- 記法の解析部品（`markup`・`rst`・`myst`、判定ロジックの `check`）には OmegaT 依存を入れない（`PackageIndependenceTest` で確認）。
- 実装で迷った仕様（rST の解釈、OmegaT の挙動）は推測で決めず、TODO コメントと PR 説明に書いて人間に確認する。
- push や PR 作成は指示があるまでしない。
- ライセンス: GPLv3 or later（COPYING を維持）。
