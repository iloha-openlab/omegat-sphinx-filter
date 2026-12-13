# OmegaT Sphinx PO filter plugin

A file filter for [OmegaT](https://omegat.org/) to translate the PO files that
[Sphinx](https://www.sphinx-doc.org/) generates (`sphinx-build -b gettext`, `sphinx-intl update`).

It reads and writes PO files exactly like OmegaT's built-in PO filter, and in addition protects the inline
markup in the messages, so that a translation cannot break it: reStructuredText for messages from `.rst` files,
and MyST Markdown (myst-parser, myst-nb) for messages from `.md` and `.ipynb` files. See
[MyST (Markdown)](#myst-markdown) and [Which markup an entry has](#which-markup-an-entry-has).

## reStructuredText

Markup that must not be translated is protected as a whole and shown as a tag:

| Markup in the source | Shown in OmegaT as |
|---|---|
| ` ``literal`` ` | ` ``literal`` ` (tag) |
| `` `text` `` (default role) | `` `text` `` (tag; option: translate, see below) |
| `` :ref:`label` ``, `` :doc:`path` ``, `` :kbd:`Ctrl+S` ``, `` :py:func:`name` ``, … (roles not to translate) | the same (tag) |
| `\|substitution\|`, `[#]_`, `[1]_`, `[#name]_`, `[*]_`, `[CITATION]_` | the same (tag) |

Markup whose content is translated becomes a pair of tags around the content, like the tags of HTML files:

| Markup in the source | Shown in OmegaT as |
|---|---|
| `` :guilabel:`Save` ``, `` :menuselection:`File --> Exit` `` (other roles) | `<g0>Save</g0>`, `<m1>File --> Exit</m1>` |
| `` :ref:`Getting started <start>` `` (title of a role not to translate) | `<r0>Getting started</r0>` |
| `` `QGIS <https://qgis.org>`_ ``, `` `anonymous`__ `` | `<a0>QGIS</a0>`, `<a1>anonymous</a1>` |
| `**strong**`, `*emphasis*` | `<b0>strong</b0>`, `<i1>emphasis</i1>` |

The tooltip of a tag shows the markup it stands for. When the translation is written, every tag is replaced by
its markup, wherever the translator moved it. OmegaT's tag validation (`Tools > Check Issues`) reports missing,
altered and broken tags; check *Allow translated tags to be in a different order*
(`Options > Preferences… > Tag Processing`) when the translation needs the tags in another order. Markup in existing translations (msgstr) that matches markup of the source gets the
same tags when the file is loaded.

Inline markup is recognized following the
[inline markup recognition rules](https://docutils.sourceforge.io/docs/ref/rst/restructuredtext.html#inline-markup-recognition-rules)
of reStructuredText, as docutils applies them. For example, ` この``from``句は ` is not markup for docutils
(a Japanese letter touches the markup), so it is not protected either.

## MyST (Markdown)

Messages from `.md` and `.ipynb` files are MyST Markdown. Protected as a whole:

| Markup in the source | Shown in OmegaT as |
|---|---|
| `` `code` ``, ` ``code`` ` | the same (tag) |
| `` {class}`~pkg.Name` ``, `` {ref}`label` ``, … (roles not to translate, the same list as for reStructuredText) | the same (tag) |
| `<https://example.org>`, `[^note]`, `<br>`, `<a id="x"></a>`, `{.class #id}` | the same (tag) |

Translated, with a pair of tags around the text:

| Markup in the source | Shown in OmegaT as |
|---|---|
| `[the guide](install.md)`, `[text](#anchor)`, `[text][label]` | `<a0>the guide</a0>` |
| `![a diagram](images/x.png)` | `<m0>a diagram</m0>` |
| `` {ref}`Getting started <start>` ``, `` {guilabel}`Save` `` | `<r0>Getting started</r0>`, `<g0>Save</g0>` |
| `<a href="#arrays">Arrays</a>` | `<a0>Arrays</a0>` |
| `**strong**`, `__strong__`, `*emphasis*`, `_emphasis_` | `<b0>strong</b0>`, `<i1>emphasis</i1>` |

Markup may be nested: `` [`linkml config`](config.md) `` becomes `` <a0>`linkml config`</a0> ``, where the code
is a protected tag inside the link text.

Markup is recognized following [CommonMark](https://spec.commonmark.org/0.31.2/), as markdown-it (the parser of
myst-parser) applies it. Unlike reStructuredText, code touching Japanese text (``この`from`句``) is markup.
Collapsed and shortcut reference links (`[text][]`, `[text]`) stay text, because without the link definitions
they cannot be told from text in brackets. Math with dollars (`$x$`, extension `dollarmath`) is not protected.

## Which markup an entry has

Sphinx writes the source files of each message in its reference comments (`#: ../../intro/install.md:12`).
With *Inline markup to protect* set to *By source file* (the default), the filter uses them for each entry:

- `.rst`: reStructuredText;
- `.md`, `.ipynb`: MyST;
- no source file: reStructuredText. Extensions such as autodoc (`docstring of pkg.func`) and sphinx-click
  (`../../linkml generate owl:1`) write the object or command instead of a file, and they produce
  reStructuredText even when they are called from a MyST page;
- otherwise nothing is protected, as with the built-in PO filter: entries without reference, and entries from
  both reStructuredText and MyST (an `.rst` and an `.md` file, or an `.md` file and a docstring). The number of
  such entries in each file is written to the OmegaT log.

## Requirements

OmegaT 6.1.1 or later. The plugin reports an error on older versions and does not register the filter.

## Installation

1. Download the zip file from the releases page and extract the jar file from it.
2. Put the jar file into the `plugins` folder of your OmegaT configuration folder
   (`Options > Access Configuration Folder` opens it; create `plugins` if it does not exist), or into the
   `plugins` folder of the OmegaT installation.
3. Restart OmegaT.

## Use the filter instead of the built-in PO filter

OmegaT uses the first enabled filter that accepts a file, and the built-in PO filter comes first. Disable it
and enable this filter, either for all projects or for one project:

- All projects: `Options > Preferences… > Global File Filters`.
- One project: `Project > Properties… > Local File Filters…`, then check *Use local file filter settings*.

In the list of filters:

1. Uncheck **PO** (the built-in PO filter).
2. Check **PO files (Sphinx / reStructuredText)**.
3. Select it and press `Options…` to change its options if needed.
4. Close the dialogs with `OK` and reload the project (`Project > Reload`).

Do the opposite to go back to the built-in filter.

## Options

Besides the options of the built-in PO filter:

| Option | Default | Meaning |
|---|---|---|
| Inline markup to protect | By source file | *By source file*: see [Which markup an entry has](#which-markup-an-entry-has). *reStructuredText* or *MyST (Markdown)*: every entry. *None*: the filter behaves exactly like the built-in PO filter. |
| Roles not to translate (reStructuredText and MyST) | `ref,doc,numref,kbd,file,envvar,option,program,term,abbr,download,math,class,func,meth,attr,mod,data,const,exc,obj,samp,command,code,*:*` | Comma separated role names whose content is protected. `*` matches any characters: `py:*`, or `*:*` for every role with a domain. `Defaults` restores the list. |
| Interpreted text without role (`` `text` ``) (reStructuredText only) | Protect | `Translate` leaves the text translatable. |
| Markup touching CJK text in translations (reStructuredText only) | Leave as it is | See [Markup in CJK text](#markup-in-cjk-text). |

In `omegat/filters.xml` of a project, the options are stored as `inlineMarkup` (`auto` / `rst` / `myst` /
`none`; other values are `auto`),
`rstNonTranslatableRoles`, `rstDefaultRole` (`protect` / `translate`) and `rstCjkBoundary` (`off` / `warn` /
`fix`).

Projects that stored `inlineMarkup=rst` or `none` with an earlier version keep that behaviour; a project without
the option now uses `auto`.

These options change the segments OmegaT shows (which markup becomes a tag), so set them before you start
translating. Translations already made remain in the project memory, but segments whose tags change do not
find them as exact matches any more.

## Markup in CJK text

reStructuredText recognizes inline markup only when the start-string is preceded, and the end-string followed,
by whitespace or punctuation. Japanese, Chinese and Korean sentences have no spaces between words, so a
translation such as `この``from``句は` is written as plain text, and Sphinx warns
`Inline literal start-string without end-string`. An escaped space, which reStructuredText removes, makes it
markup: `この\ ``from``\ 句は`.

The option *Markup touching CJK text in translations* (`rstCjkBoundary`) handles this when the translated
file is written:

- *Leave as it is* (`off`): write the translation as it is.
- *Warn in the log* (`warn`): write it as it is and log a warning with the file name and the start of the
  msgid, for each segment that needs `\ `.
- *Insert "\ " when writing* (`fix`): insert `\ ` where a CJK letter or digit touches markup. Nothing is
  inserted next to whitespace or punctuation (`、` `。` `「` `」` included), which reStructuredText accepts, nor
  where `\ ` is already there. Translations in OmegaT do not change, only the written file.

Only entries handled as reStructuredText are changed. In MyST, `\ ` is not an escape and would show as a
backslash, so entries from `.md` and `.ipynb` files are written as they are.

Markup is found where the filter put it back: the tags and the protected parts of the segment. Markup the
translator typed that is not in the source is not checked. Messages without translation are written as in the
source.

To check a translated file with Sphinx, put it where the project's `locale_dirs` points
(`locales/<language>/LC_MESSAGES/` by default) and build that language with warnings as errors:

```
sphinx-build -b html -D language=ja -E -W --keep-going source build/html-ja
```

With markup not recognized, docutils reports
`Inline literal start-string without end-string` or
`Inline interpreted text or phrase reference start-string without end-string` with the line of the source and
`<translated>`.

## Build

```
./gradlew build       # compile, test, check formatting
./gradlew distZip     # build/distributions/*.zip
```

Gradle runs on JDK 17; the plugin is compiled for Java 11.

## License

GNU General Public License version 3 or later. See `COPYING`.

The PO filter is derived from the PO filter of OmegaT 6.1.1. The opener/closer pairs used to recognize inline
markup are taken from docutils (2-Clause BSD license).
