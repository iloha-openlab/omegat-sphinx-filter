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

import java.util.List;

/**
 * Finds inline markup in a segment of lightweight markup text.
 *
 * <p>Implementations do not depend on OmegaT; converting the result into OmegaT's protected parts or tags is done by
 * the filter.
 */
public interface InlineMarkupProtector {

    /**
     * Finds the inline markup in a text.
     *
     * @param text the text, for example an unescaped msgid of a PO file
     * @return the spans found, ordered by start and, for the same start, outer span first; empty when there is
     *     none. Spans do not overlap partially: a span is either apart from another or lies within its content
     *     ({@code [contentStart, contentEnd)}), as code inside the text of a link. Only spans with translatable
     *     content contain other spans.
     */
    List<MarkupSpan> find(String text);
}
