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
package tokyo.northside.omegat.filters.sphinxpo;

import org.omegat.core.data.ProtectedPart;
import org.omegat.util.TagUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import tokyo.northside.omegat.filters.sphinxpo.rst.InlineMarkupProtector;
import tokyo.northside.omegat.filters.sphinxpo.rst.MarkupSpan;
import tokyo.northside.omegat.filters.sphinxpo.rst.RstInlineMarkupProtector;

/**
 * Converts the inline markup found by an {@link InlineMarkupProtector} into OmegaT's protected parts. This is the
 * only place where the OmegaT-independent {@code rst} package meets OmegaT's data types.
 */
final class RstMarkupAdapter {

    private final InlineMarkupProtector protector;

    RstMarkupAdapter(InlineMarkupProtector protector) {
        this.protector = protector;
    }

    /**
     * Creates the adapter configured by the filter options.
     *
     * @return the adapter, or null when inline markup handling is off ({@code inlineMarkup=none})
     */
    static RstMarkupAdapter fromOptions(Map<String, String> options) {
        if (SphinxPoFilter.INLINE_MARKUP_NONE.equalsIgnoreCase(options.get(SphinxPoFilter.OPTION_INLINE_MARKUP))) {
            return null;
        }
        String roles = options.get(SphinxPoFilter.OPTION_RST_NON_TRANSLATABLE_ROLES);
        Set<String> nonTranslatableRoles = roles == null
                ? RstInlineMarkupProtector.DEFAULT_NON_TRANSLATABLE_ROLES
                : RstInlineMarkupProtector.parseRoleList(roles);
        RstInlineMarkupProtector.DefaultRole defaultRole = SphinxPoFilter.RST_DEFAULT_ROLE_TRANSLATE.equalsIgnoreCase(
                        options.get(SphinxPoFilter.OPTION_RST_DEFAULT_ROLE))
                ? RstInlineMarkupProtector.DefaultRole.TRANSLATE
                : RstInlineMarkupProtector.DefaultRole.PROTECT;
        return new RstMarkupAdapter(new RstInlineMarkupProtector(nonTranslatableRoles, defaultRole));
    }

    /**
     * Protected parts for the markup of a segment that is protected as a whole.
     *
     * <p>OmegaT matches protected parts by text, in list order ({@code TagUtil.buildTagList}), so the parts are
     * unique and the longest come first: a shorter part cannot then claim text inside a longer one. Parts of equal
     * length keep the order of the source.
     *
     * @param text the source text of the segment, may be null
     * @return the parts, or null when there are none; the list is mutable, so that {@code
     *     TagUtil.applyCustomProtectedParts} can add the printf placeholders to it
     */
    List<ProtectedPart> protectedParts(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        List<MarkupSpan> spans = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (MarkupSpan span : protector.find(text)) {
            if (!span.isTranslatableContent() && seen.add(span.text(text))) {
                spans.add(span);
            }
        }
        if (spans.isEmpty()) {
            return null;
        }
        spans.sort(Comparator.comparingInt((MarkupSpan s) -> s.getEnd() - s.getStart())
                .reversed());
        List<ProtectedPart> parts = new ArrayList<>(spans.size());
        for (MarkupSpan span : spans) {
            parts.add(toProtectedPart(span.text(text), details(text, span)));
        }
        return parts;
    }

    /**
     * Makes a protected part exactly as OmegaT makes those of its own patterns, so that word counts, uniqueness and
     * matching follow the user's statistics settings.
     */
    private static ProtectedPart toProtectedPart(String text, String details) {
        ProtectedPart part = TagUtil.applyCustomProtectedParts(text, Pattern.compile(Pattern.quote(text)), null)
                .get(0);
        part.setDetailsFromSourceFile(details);
        return part;
    }

    /** Text of the tooltip of the tag. */
    private static String details(String text, MarkupSpan span) {
        switch (span.getKind()) {
            case LITERAL:
                return SphinxPoStrings.getString("RST_DETAILS_LITERAL");
            case INTERPRETED:
                return SphinxPoStrings.getString("RST_DETAILS_INTERPRETED");
            case ROLE:
                return SphinxPoStrings.getString("RST_DETAILS_ROLE", span.getRole());
            case HYPERLINK_REFERENCE:
                return SphinxPoStrings.getString("RST_DETAILS_HYPERLINK");
            case SUBSTITUTION_REFERENCE:
                return SphinxPoStrings.getString("RST_DETAILS_SUBSTITUTION", span.text(text));
            case FOOTNOTE_REFERENCE:
                return SphinxPoStrings.getString("RST_DETAILS_FOOTNOTE");
            case CITATION_REFERENCE:
                return SphinxPoStrings.getString("RST_DETAILS_CITATION");
            default:
                return span.text(text);
        }
    }
}
