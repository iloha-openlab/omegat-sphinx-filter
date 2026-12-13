# Sphinx PO sample

Test data for the OmegaT Sphinx PO filter plugin.

- `source/` is an original reStructuredText document written for these tests; it is not copied from any
  other documentation. It is distributed under the same license as this plugin (GPLv3 or later).
- `index.pot` was generated from it by Sphinx 9.1.1 (`sphinx-build -b gettext`).
- `index-ja.po` was created from `index.pot` with Babel 2.19.0 (`pybabel init -l ja --no-wrap`), as
  `sphinx-intl update` does.

To regenerate (the reference paths in the catalogs are relative only when the output directory is inside
this directory):

```
cd src/test/resources/test/data/filters/sphinxpo/sphinx-sample
sphinx-build -b gettext source build/gettext
pybabel init -i build/gettext/index.pot -d build/locale -l ja -D index --no-wrap
cp build/gettext/index.pot index.pot
cp build/locale/ja/LC_MESSAGES/index.po index-ja.po
rm -r build
```

`index-ja-translated.po` is `index-ja.po` with Japanese translations of some messages, written for these
tests. Some translations put the markup in another order than the source, or add markup the source does not
have.
