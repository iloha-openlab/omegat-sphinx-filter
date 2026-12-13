# Claude Code への依頼プロンプト（段階別）

`.claude/CLAUDE.md` と `.claude/rules/*.md` をリポジトリに置いてから、上から順に 1 つずつ依頼する。
各段階の終わりに `./gradlew build` が通ることを確認してから次へ進む。

---

## 段階 0: テンプレートの整備

```
.claude/rules/build.md を読み、「このプロジェクト用に直すもの」を実施してください。ビルド設定・CI のバージョン類は変更しないでください。

- SphinxPoFilterPlugin（loadPlugins/unloadPlugins だけ。登録はまだ空でよい）を作る
- src/testFixtures の補助クラスは残し、DokuWiki のサンプルを消しても ./gradlew build（testFixtures のコンパイルを含む）が通ることを確認する
- 生成 jar の MANIFEST.MF の内容を報告する

コミットは「build:」「chore:」に分けてください。
```

## 段階 1: PoFilter のコピー（機能変更なし）

```
.claude/rules/copy-source.md と .claude/rules/testing.md を読み、OmegaT v6.1.1 から PoFilter 一式を取り込んで
SphinxPoFilter として動くようにしてください。

- 最初のコミットは、パッケージ名・クラス名・リソースキーの置き換えだけにする
- SphinxPoFilterPlugin で Core.registerFilterClass する
- POFilterTest を SphinxPoFilterTest として移植し、全部通す

本体の PoFilter とまったく同じ挙動であることが目標です。差が出た箇所があれば報告してください。
```

## 段階 2: rST 解析部品

```
.claude/rules/rst-protector.md と .claude/rules/testing.md を読み、tokyo.northside.omegat.filters.sphinxpo.rst パッケージに
InlineMarkupProtector / RstInlineMarkupProtector / MarkupSpan を実装してください。

- 先にテストを書く。ルールに挙げた例をすべて含める
- 判断に迷ったケースは TODO と一覧にして報告する
```

## 段階 3: フィルターへの統合（第1段階：丸ごと保護）

```
.claude/rules/filter-integration.md の「第1段階」と「オプション」を実装してください（rstCjkBoundary はまだ不要）。

- オプション inlineMarkup / rstNonTranslatableRoles / rstDefaultRole を追加し、オプションダイアログにも出す
- テスト: inlineMarkup=none で段階 1 のテストがすべて同じ結果になること、Sphinx PO サンプルの保護部分、ラウンドトリップ
- .claude/rules/testing.md の「Transifex 往復のテスト」5〜7 もこの段階で通す
- README に、内蔵 PO フィルターを無効にする手順を書く（.claude/rules/build.md 参照）
```

## 段階 4: 中身を訳すマークアップ（タグ化）

```
.claude/rules/filter-integration.md の「第2段階」を実装してください。

- 訳文でタグの順序が入れ替わっても正しく戻ること、タグ検証で対応が崩れたものが検出されることをテストする（testing.md の 8）
```

## 段階 5: CJK 境界

```
.claude/rules/cjk-boundary.md に従い、オプション rstCjkBoundary（off / warn / fix）を実装してください。
```

## 段階 6: MyST 対応と記法の自動判定（LinkML での試行のため）

```
.claude/rules/myst.md、.claude/rules/filter-integration.md の「エントリーごとの記法の判定」、
.claude/rules/cjk-boundary.md を読み、MyST 対応を追加してください。段階 5 までの実装とテストは壊さないこと。

- まず src/test/resources/test/data/filters/sphinxpo/linkml/ に置いた LinkML の PO サンプルを見て、
  実際に使われている記法の一覧を報告してから実装する
- MystInlineMarkupProtector を実装する（OmegaT 非依存。MarkupSpan など共通の型は中立なパッケージへ移してよい）
- 参照コメントの拡張子でエントリーごとに rST / MyST を選ぶ inlineMarkup=auto を追加し、既定値を rst から auto に変える
  （既存プロジェクトの設定値 rst / none の挙動は変えない）
- 段階 5 の CJK 境界の補正が MyST 由来のエントリーに適用されないよう修正し、テストする
- 判定できなかったエントリーは保護しないこと、その件数がログに出ることをテストする
```

## 段階 7: 問題の確認（Issues）への独自チェック

```
.claude/rules/issue-checks.md を読み、マークアップの崩れを検出する独自チェックを追加してください。段階 6 までの実装とテストは壊さないこと。

- 実装の前に、v6.1.1 の SourceTextEntry から PO の参照コメント（記法の判定に使う情報）が取れるかをソースで確認して報告する
- 判定ロジック（check パッケージ、OmegaT 非依存）を先にテスト付きで作り、そのあと IIssueProvider のアダプター（issues パッケージ）を作る
- SphinxPoFilterPlugin.loadPlugins() で IssueProviders.addIssueProvider により登録する
- 内蔵 PO フィルターで読み込んだプロジェクトでも動くこと、タグ検証と重複して報告しないことをテストする
- 自動修正とコマンドラインからの実行は範囲外
```

---

### 共通の追記（必要なときに各プロンプトの末尾へ）

```
作業後に、変更の要約・未解決の点・次の段階に持ち越す TODO を短く報告してください。
```
