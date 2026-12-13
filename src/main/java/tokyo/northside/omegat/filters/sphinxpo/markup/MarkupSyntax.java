/*
 * OmegaT Sphinx PO filter plugin
 *
 * Copyright (C) 2026 Hiroshi Miura
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package tokyo.northside.omegat.filters.sphinxpo.markup;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** The lightweight markup language of a PO entry made by Sphinx, chosen by the source files the entry comes from. */
public enum MarkupSyntax {
    /** reStructuredText, from {@code .rst} files. */
    RST,
    /** MyST Markdown, from {@code .md} files (myst-parser) and {@code .ipynb} notebooks (myst-nb). */
    MYST;

    /** {@code :line} at the end of a reference. */
    private static final Pattern LINE_NUMBER = Pattern.compile(":[0-9]+$");

    /**
     * Chooses the markup by the reference comments of a PO entry ({@code #: ../../docs/foo.rst:12}).
     *
     * <p>Sphinx writes one reference per source location, {@code path:line}, separated by spaces. Each reference is
     * classified by the extension of its path: {@code .rst} is {@link #RST}; {@code .md} and {@code .ipynb} are
     * {@link #MYST}.
     *
     * <p>A reference with no such extension comes from content that a Sphinx extension generates, such as autodoc
     * docstrings ({@code docstring of mod.func:1}) or sphinx-click ({@code ../../linkml generate owl:1}). Such a
     * path contains spaces, so the words up to the next {@code :line} are taken as one reference. These extensions
     * pass reStructuredText to docutils whatever the markup of the page that calls them, so such a reference counts
     * as {@link #RST}.
     *
     * <p>Not determined, so null:
     *
     * <ul>
     *   <li>no reference;
     *   <li>references of different markups ({@code a.rst:1 b.md:2}), including a MyST file together with generated
     *       content ({@code b.md:2 docstring of x.y:1}).
     * </ul>
     *
     * @param references the reference comments, without {@code "#: "}, one or more per line; may be null
     * @return the markup, or null when it cannot be determined
     */
    public static MarkupSyntax fromReferences(String references) {
        if (references == null) {
            return null;
        }
        Set<MarkupSyntax> found = EnumSet.noneOf(MarkupSyntax.class);
        for (String path : paths(references)) {
            MarkupSyntax syntax = fromPath(path);
            // generated content (autodoc, sphinx-click) is reStructuredText
            found.add(syntax != null ? syntax : RST);
        }
        return found.size() == 1 ? found.iterator().next() : null;
    }

    /** The paths of the references, without {@code :line}. */
    static List<String> paths(String references) {
        List<String> paths = new ArrayList<>();
        for (String line : references.split("\\R")) {
            StringBuilder current = new StringBuilder();
            for (String word : line.trim().split("\\s+")) {
                if (word.isEmpty()) {
                    continue;
                }
                if (current.length() > 0) {
                    current.append(' ');
                }
                current.append(word);
                // a reference ends at ":line", or at a known source file (written without line number)
                if (LINE_NUMBER.matcher(word).find() || fromPath(word) != null) {
                    paths.add(LINE_NUMBER.matcher(current).replaceFirst(""));
                    current.setLength(0);
                }
            }
            if (current.length() > 0) {
                paths.add(current.toString());
            }
        }
        return paths;
    }

    /** The markup of a source file by its extension, or null for other files. */
    static MarkupSyntax fromPath(String path) {
        String p = LINE_NUMBER.matcher(path).replaceFirst("").toLowerCase(Locale.ROOT);
        if (p.endsWith(".rst")) {
            return RST;
        }
        if (p.endsWith(".md") || p.endsWith(".ipynb")) {
            return MYST;
        }
        return null;
    }
}
