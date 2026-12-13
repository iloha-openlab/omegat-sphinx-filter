# OmegaT Sphinx PO filter plugin

A file filter for [OmegaT](https://omegat.org/) to translate the PO files that
[Sphinx](https://www.sphinx-doc.org/) generates (`sphinx-build -b gettext`, `sphinx-intl update`).

It reads and writes PO files exactly like OmegaT's built-in PO filter, and in addition protects the
reStructuredText inline markup in the messages, so that a translation cannot break it:

| Markup in the source | Handling |
|---|---|
| ` ``literal`` ` | protected as a whole |
| `` `text` `` (default role) | protected as a whole (option: translate) |
| `` :ref:`label` ``, `` :doc:`path` ``, `` :kbd:`Ctrl+S` ``, `` :py:func:`name` ``, … (roles not to translate) | protected as a whole |
| `\|substitution\|`, `[#]_`, `[1]_`, `[#name]_`, `[*]_`, `[CITATION]_` | protected as a whole |

Protected markup appears as a tag in OmegaT's editor; OmegaT's tag validation reports translations in which
it is missing or altered. Markup whose content is translated, such as `` :guilabel:`Save` ``,
`` :ref:`Text <label>` ``, `` `Text <https://…>`_ ``, `**strong**` and `*emphasis*`, is left as text for now.

Inline markup is recognized following the
[inline markup recognition rules](https://docutils.sourceforge.io/docs/ref/rst/restructuredtext.html#inline-markup-recognition-rules)
of reStructuredText, as docutils applies them. For example, ` この``from``句は ` is not markup for docutils
(a Japanese letter touches the markup), so it is not protected either.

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
| Protect reStructuredText inline markup | on | Off: the filter behaves exactly like the built-in PO filter. |
| Roles not to translate | `ref,doc,numref,kbd,file,envvar,option,program,term,abbr,download,math,class,func,meth,attr,mod,data,const,exc,obj,samp,command,code,*:*` | Comma separated role names whose content is protected. `*` matches any characters: `py:*`, or `*:*` for every role with a domain. `Defaults` restores the list. |
| Interpreted text without role (`` `text` ``) | Protect | `Translate` leaves the text translatable. |

In `omegat/filters.xml` of a project, the options are stored as `inlineMarkup` (`rst` / `none`),
`rstNonTranslatableRoles` and `rstDefaultRole` (`protect` / `translate`).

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
