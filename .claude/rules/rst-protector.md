---
paths:
  - "src/main/java/tokyo/northside/omegat/filters/sphinxpo/rst/**"
  - "src/test/java/tokyo/northside/omegat/filters/sphinxpo/rst/**"
---

# rST 解析部品

## 構成（OmegaT に依存しない純 Java）

`InlineMarkupProtector`・`MarkupSpan`・`RoleSet` は段階 6 で中立な `markup` パッケージへ移した（MyST 部品と共通）。

```
interface InlineMarkupProtector {
    List<MarkupSpan> find(String text);   // 位置・種類・保護/翻訳対象の区別を返す
}
final class RstInlineMarkupProtector implements InlineMarkupProtector { ... }
record/class MarkupSpan { int start; int end; Kind kind; boolean translatableContent; String role; ... }
```

- このパッケージは **OmegaT のクラスを import しない**。OmegaT なしで単体テストでき、フィルターとの境界をはっきりさせるため。
- OmegaT への変換（`ProtectedPart` やタグ化）はフィルター側のアダプター 1 か所に閉じ込める。
- 設定（訳さないロール一覧、既定ロールの扱い）はコンストラクタで受け取る。

## 対象とするインラインマークアップ

| 原文 | 扱い |
|---|---|
| ``` ``literal`` ``` | 全体を保護 |
| `` `text` ``（既定ロール） | オプション: 保護 / 翻訳 |
| `` :role:`target` ``（訳さないロール） | 全体を保護 |
| `` :ref:`Text <label>` `` | `:ref:` と `` `<label>` `` 部分は保護、Text は翻訳 |
| `` :guilabel:`Save` `` / `:menuselection:` など訳すロール | ロール記号は保護、中身は翻訳 |
| `` `Text <https://…>`_ `` / `__` | `<URL>`_ 部分は保護、Text は翻訳 |
| `|subst|` | 全体を保護 |
| `[#]_` `[#name]_` `[1]_` `[*]_` | 全体を保護 |
| `**strong**` `*emphasis*` | 記号のみ保護（第2段階） |

## 認識規則

- docutils のインラインマークアップ認識規則に従う（開始文字列の直前・終了文字列の直後の文字の条件、エスケープ `\`）。
  https://docutils.sourceforge.io/docs/ref/rst/restructuredtext.html#inline-markup-recognition-rules
- テストのコメントに、根拠とした条項を書く。
- 曖昧なときは **保護しない**（誤って翻訳不能にするより安全）。

## テストで必ず扱う例

``from``、`from`、:ref:`label`、:ref:`Text <label>`、:guilabel:`Save`、:menuselection:`A --> B`、
`QGIS <https://qgis.org>`_、`anon`__、|qgis|、[#]_、[1]_、**bold**、*em*、エスケープ \`、
2*3*4 のような非マークアップ、CJK 文字に接したもの（認識されない側の例）。
各種別について、認識する例と認識しない例の両方を書く。
