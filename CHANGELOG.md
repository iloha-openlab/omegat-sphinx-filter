# Change Log
All notable changes to this project will be documented in this file.

## [Unreleased]

### Added
- PO filter "PO files (Sphinx / reStructuredText)", derived from the PO filter of OmegaT 6.1.1, with the same
  options and output.
- Protection of reStructuredText inline markup as OmegaT tags: inline literals, roles not to translate,
  interpreted text with the default role, substitution, footnote and citation references.
- Markup with translatable content as paired OmegaT tags (`<g0>Save</g0>`): translatable roles, titles of
  cross-reference roles, hyperlinks, strong and emphasis. Tags are restored wherever the translator moves them;
  markup of existing translations gets the tags of the source.
- Option `rstCjkBoundary` (`off` / `warn` / `fix`): warn about or insert `\ ` where markup touches CJK text in
  a translation, so that reStructuredText recognizes it.
- Options `inlineMarkup`, `rstNonTranslatableRoles`, `rstDefaultRole` and `rstCjkBoundary`, also in the options
  dialog.
- Error message on OmegaT versions older than 6.1.1.

### Changed

### Fixed

[Unreleased]: https://github.com/iloha-openlab/omegat-sphinx-filter/commits/main
