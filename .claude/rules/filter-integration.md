---
paths:
  - "src/main/java/tokyo/northside/omegat/filters/sphinxpo/*.java"
  - "src/main/java/tokyo/northside/omegat/filters/sphinxpo/*.form"
  - "src/test/java/tokyo/northside/omegat/filters/sphinxpo/*.java"
---

# フィルターへの統合

## OmegaT への渡し方

### 第1段階: 丸ごと保護

- 全体を保護する種別だけを `ProtectedPart` で渡す。
- `ProtectedPart` は位置ではなく **文字列で照合される**（`TagUtil.applyCustomProtectedParts` 参照）。
  同じ文字列はセグメント内ですべて保護される点に注意。
- `detailsFromSourceFile` にはロール名などを入れて、ツールチップで分かるようにする。
- 本体の既存処理 `TagUtil.applyCustomProtectedParts(...)` には、先に作った rST の保護部分リストを渡してマージする（交差を防ぐため）。

### 第2段階: 中身を訳すもの

- `:guilabel:` などの訳すロール、`:ref:`Text <label>``、ハイパーリンク、強調が対象。
- OmegaT タグ（`<g0>…</g0>` 形式、`PatternConsts.OMEGAT_TAG`）への変換と、`translateFile` 時の逆変換で実装する。
- タグの省略形と元の文字列との対応は、セグメントごとに一意に戻せるようにする。
- 対になったタグとして検証されるようにする。訳文でタグの順序が入れ替わっても正しく戻すこと。
- 第1段階の `ProtectedPart` と同じ箇所を二重に処理しない。

## エントリーごとの記法の判定（段階 6 で実装）

Sphinx が生成する PO の参照コメント（`#: ../../docs/foo.rst:12`）の拡張子で、エントリーごとに使う解析部品を選ぶ。

- `.rst` → `RstInlineMarkupProtector`
- `.md` / `.ipynb` → `MystInlineMarkupProtector`
- 拡張子のない参照（autodoc の `docstring of mod.func:1`、sphinx-click の `../../linkml generate owl:1` など、
  拡張機能が生成した内容）→ rST として扱う。これらは呼び出し元のページの記法にかかわらず rST を docutils に渡すため
  （2026-12-13 に作者が決定。LinkML の cli.po などで大半のエントリーが保護されなかったため）。
- 参照コメントがない、rST と MyST が混ざる（`.rst` と `.md`、`.md` と拡張子のない参照）→ 保護しない（安全側）。件数をログに出す。
- 判定処理は OmegaT 非依存の部品にして単体テストを書く。

## オプション（`changeOptions()` / ダイアログ）

| キー | 値 | 既定 |
|---|---|---|
| `inlineMarkup` | `none` / `rst` / `myst` / `auto`（未知の値は `auto`） | `auto`（段階 5 までは `rst`） |
| `rstNonTranslatableRoles`（MyST のロールにも適用） | カンマ区切り | `RoleSet.DEFAULT_NON_TRANSLATABLE_ROLES_LIST`（`ref,doc,numref,kbd,file,envvar,option,program,term,abbr,download,math,class,func,meth,attr,mod,data,const,exc,obj,samp,command,code,*:*`） |
| `rstDefaultRole` | `protect` / `translate` | `protect` |
| `rstCjkBoundary` | `off` / `warn` / `fix` | `off` |

- キー名は本体 PoFilter の既存オプション（`disallowBlank` など）と衝突しないようにする。保存済みのプロジェクト設定を壊さないよう、
  既存のキー名と値は変えない（新しい値を足すときは、未知の値の扱いを決めてテストする）。
- `inlineMarkup=none` のときの挙動は本体 PoFilter と完全に同じにする。
