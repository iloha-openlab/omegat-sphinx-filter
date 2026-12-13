---
paths:
  - "src/main/java/tokyo/northside/omegat/filters/sphinxpo/**"
  - "src/test/java/tokyo/northside/omegat/filters/sphinxpo/**"
---

# CJK 境界（オプション `rstCjkBoundary`）

rST では、インラインマークアップの開始文字列の直前・終了文字列の直後に、日本語などの文字が接していると認識されない。

```
（NG）この``from``句は      （OK）この\ ``from``\ 句は
```

- `off`: 何もしない。
- `warn`: 補わずにログへ警告を出す。セグメントを特定できる情報（ファイル、msgid の先頭など）を含める。
- `fix`: 書き出し時に `\ ` を補う。
  - 補うのは、マークアップの境界に CJK 文字が直接接している場合だけ。
  - すでに `\ ` があれば補わない（二重にしない）。
  - 空白や句読点のように、rST の規則上すでに認識される文字が接している場合は補わない。
- 判定処理は `rst` パッケージ（OmegaT 非依存）に置き、フィルターは書き出し時に呼ぶだけにする。
- テスト: 補う必要がある例、ない例、すでに補ってある例。
- 可能なら、生成した PO を sphinx-build で通して警告が出ないことを確かめる手順を README に書く（CI には入れなくてよい）。
