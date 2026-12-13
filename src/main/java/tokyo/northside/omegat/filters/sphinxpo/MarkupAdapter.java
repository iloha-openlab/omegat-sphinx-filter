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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tokyo.northside.omegat.filters.sphinxpo.markup.InlineMarkupProtector;
import tokyo.northside.omegat.filters.sphinxpo.markup.MarkupSpan;
import tokyo.northside.omegat.filters.sphinxpo.markup.MarkupSyntax;
import tokyo.northside.omegat.filters.sphinxpo.markup.RoleSet;
import tokyo.northside.omegat.filters.sphinxpo.myst.MystInlineMarkupProtector;
import tokyo.northside.omegat.filters.sphinxpo.rst.CjkBoundary;
import tokyo.northside.omegat.filters.sphinxpo.rst.RstInlineMarkupProtector;

/**
 * Converts the inline markup found by an {@link InlineMarkupProtector} into OmegaT's protected parts and tags, and
 * back. This is the only place where the OmegaT-independent {@code markup}, {@code rst} and {@code myst} packages
 * meet OmegaT's data types.
 */
final class MarkupAdapter {

    private final InlineMarkupProtector protector;
    private final MarkupSyntax syntax;

    MarkupAdapter(InlineMarkupProtector protector, MarkupSyntax syntax) {
        this.protector = protector;
        this.syntax = syntax;
    }

    /** The markup language this adapter handles. */
    MarkupSyntax getSyntax() {
        return syntax;
    }

    /** Creates the reStructuredText adapter configured by the filter options. */
    static MarkupAdapter rst(Map<String, String> options) {
        RstInlineMarkupProtector.DefaultRole defaultRole = SphinxPoFilter.RST_DEFAULT_ROLE_TRANSLATE.equalsIgnoreCase(
                        options.get(SphinxPoFilter.OPTION_RST_DEFAULT_ROLE))
                ? RstInlineMarkupProtector.DefaultRole.TRANSLATE
                : RstInlineMarkupProtector.DefaultRole.PROTECT;
        return new MarkupAdapter(
                new RstInlineMarkupProtector(nonTranslatableRoles(options), defaultRole), MarkupSyntax.RST);
    }

    /** Creates the MyST adapter configured by the filter options. */
    static MarkupAdapter myst(Map<String, String> options) {
        // TODO(stage 6): no option for the MyST extension dollarmath yet; LinkML does not enable it
        return new MarkupAdapter(
                new MystInlineMarkupProtector(new RoleSet(nonTranslatableRoles(options)), false), MarkupSyntax.MYST);
    }

    /** Option {@code rstNonTranslatableRoles}, which applies to the roles of MyST as well. */
    private static Set<String> nonTranslatableRoles(Map<String, String> options) {
        String roles = options.get(SphinxPoFilter.OPTION_RST_NON_TRANSLATABLE_ROLES);
        return roles == null ? RoleSet.DEFAULT_NON_TRANSLATABLE_ROLES : RoleSet.parseRoleList(roles);
    }

    /**
     * Converts the inline markup of a segment for OmegaT.
     *
     * <ul>
     *   <li>Markup protected as a whole stays in the text and becomes a protected part.
     *   <li>Markup with translatable content becomes a pair of OmegaT tags around the content, such as {@code
     *       <g0>Save</g0>} for {@code :guilabel:`Save`}; the tags are protected parts too, whose details are the
     *       original markup.
     * </ul>
     *
     * <p>OmegaT matches protected parts by text, in list order ({@code TagUtil.buildTagList}). The parts protected
     * as a whole are therefore unique and the longest come first, so that a shorter part cannot claim text inside a
     * longer one; parts of equal length keep the order of the source. The tags follow.
     *
     * @param text the source text of the segment, may be null
     */
    Segment segment(String text) {
        if (text == null || text.isEmpty()) {
            return Segment.plain(text);
        }
        List<MarkupSpan> spans = protector.find(text);
        if (spans.isEmpty()) {
            return Segment.plain(text);
        }

        List<MarkupSpan> whole = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (MarkupSpan span : spans) {
            if (!span.isTranslatableContent() && seen.add(span.text(text))) {
                whole.add(span);
            }
        }
        whole.sort(Comparator.comparingInt((MarkupSpan s) -> s.getEnd() - s.getStart())
                .reversed());
        List<ProtectedPart> parts = new ArrayList<>();
        for (MarkupSpan span : whole) {
            parts.add(toProtectedPart(span.text(text), details(text, span)));
        }

        List<TagPair> pairs = new ArrayList<>();
        List<Replacement> replacements = new ArrayList<>();
        int number = 0;
        for (MarkupSpan span : spans) {
            if (!span.isTranslatableContent()) {
                continue;
            }
            char letter = tagLetter(span);
            // a tag must not be confused with text of the source that looks like one
            while (text.contains("<" + letter + number + ">") || text.contains("</" + letter + number + ">")) {
                number++;
            }
            TagPair pair = new TagPair(
                    "<" + letter + number + ">", "</" + letter + number + ">", span.prefix(text), span.suffix(text));
            number++;
            pairs.add(pair);
            replacements.add(new Replacement(span.getStart(), span.getContentStart(), pair.open));
            replacements.add(new Replacement(span.getContentEnd(), span.getEnd(), pair.close));
            parts.add(toTagPart(pair.open, pair.openOriginal));
            parts.add(toTagPart(pair.close, pair.closeOriginal));
        }
        String tagged = Replacement.apply(text, replacements);
        List<String> wholeTexts = new ArrayList<>(whole.size());
        for (MarkupSpan span : whole) {
            wholeTexts.add(span.text(text));
        }
        return new Segment(tagged, parts.isEmpty() ? null : parts, pairs, wholeTexts, protector);
    }

    /**
     * Text {@code [start, end)} replaced by a tag: the prefix or suffix of markup with translatable content. Those of
     * nested markup do not overlap, so replacements apply in order of position.
     */
    private static final class Replacement {
        final int start;
        final int end;
        final String tag;

        Replacement(int start, int end, String tag) {
            this.start = start;
            this.end = end;
            this.tag = tag;
        }

        static String apply(String text, List<Replacement> replacements) {
            List<Replacement> sorted = new ArrayList<>(replacements);
            sorted.sort(Comparator.comparingInt((Replacement r) -> r.start).thenComparingInt(r -> r.end));
            StringBuilder sb = new StringBuilder(text.length() + 8 * sorted.size());
            int pos = 0;
            for (Replacement r : sorted) {
                sb.append(text, pos, r.start).append(r.tag);
                pos = r.end;
            }
            return sb.append(text, pos, text.length()).toString();
        }
    }

    /** Tag letter by kind of markup, as OmegaT uses the first letter of an element name. */
    private static char tagLetter(MarkupSpan span) {
        switch (span.getKind()) {
            case ROLE:
                char c = span.getRole().charAt(0);
                return c >= 'a' && c <= 'z' ? c : 'r';
            case HTML:
                char h = span.getRole().charAt(0);
                return h >= 'a' && h <= 'z' ? h : 'h';
            case HYPERLINK_REFERENCE:
                return 'a';
            case IMAGE:
                return 'm';
            case ATTRIBUTES:
                return 's';
            case STRONG:
                return 'b';
            case EMPHASIS:
                return 'i';
            case INTERPRETED:
                return 't';
            default:
                return 'x';
        }
    }

    /** A pair of OmegaT tags and the markup it stands for. */
    private static final class TagPair {
        final String open;
        final String close;
        final String openOriginal;
        final String closeOriginal;

        TagPair(String open, String close, String openOriginal, String closeOriginal) {
            this.open = open;
            this.close = close;
            this.openOriginal = openOriginal;
            this.closeOriginal = closeOriginal;
        }
    }

    /** A segment as given to OmegaT, and the conversions of its translations. */
    static final class Segment {

        private static final Pattern TAG = Pattern.compile("</?[a-z][0-9]+>");

        private final String text;
        private final List<ProtectedPart> protectedParts;
        private final List<TagPair> pairs;
        private final Map<String, String> originals = new HashMap<>();
        /** Texts of the markup protected as a whole, longest first, as OmegaT matches them. */
        private final List<String> wholeTexts;

        private final InlineMarkupProtector protector;

        private Segment(
                String text,
                List<ProtectedPart> protectedParts,
                List<TagPair> pairs,
                List<String> wholeTexts,
                InlineMarkupProtector protector) {
            this.text = text;
            this.protectedParts = protectedParts;
            this.pairs = pairs;
            this.wholeTexts = wholeTexts;
            this.protector = protector;
            for (TagPair pair : pairs) {
                originals.put(pair.open, pair.openOriginal);
                originals.put(pair.close, pair.closeOriginal);
            }
        }

        /** A segment without markup: the text as it is, no protected parts. */
        static Segment plain(String text) {
            return new Segment(text, null, Collections.emptyList(), Collections.emptyList(), null);
        }

        /** The text for OmegaT, with tags. */
        String getText() {
            return text;
        }

        /**
         * The protected parts, or null when there are none. The list is mutable, so that {@code
         * TagUtil.applyCustomProtectedParts} can add the printf placeholders to it.
         */
        List<ProtectedPart> getProtectedParts() {
            return protectedParts;
        }

        /**
         * Puts the markup back into a translation made by OmegaT. Every tag of this segment is replaced by its
         * markup wherever it is, so tags moved by the translator are restored as well; other text is kept.
         *
         * @param translation the translation with tags, may be null
         */
        String restore(String translation) {
            return restoreMarkup(translation).getText();
        }

        /**
         * Puts the markup back into a translation, as {@link #restore(String)}, and tells where the markup is in
         * the result: a tag of this segment marks the start or the end of markup, and so does the text of a part
         * protected as a whole.
         *
         * @param translation the translation with tags, may be null
         */
        Restored restoreMarkup(String translation) {
            if (translation == null) {
                return new Restored(null, new int[0], new int[0]);
            }
            StringBuilder sb = new StringBuilder(translation.length());
            List<int[]> claimed = new ArrayList<>();
            List<Integer> starts = new ArrayList<>();
            List<Integer> ends = new ArrayList<>();
            if (!originals.isEmpty()) {
                Matcher m = TAG.matcher(translation);
                int pos = 0;
                while (m.find()) {
                    String tag = m.group();
                    String original = originals.get(tag);
                    if (original == null) {
                        continue;
                    }
                    sb.append(translation, pos, m.start());
                    int begin = sb.length();
                    sb.append(original);
                    claimed.add(new int[] {begin, sb.length()});
                    if (tag.charAt(1) == '/') {
                        ends.add(sb.length());
                    } else {
                        starts.add(begin);
                    }
                    pos = m.end();
                }
                sb.append(translation, pos, translation.length());
            } else {
                sb.append(translation);
            }
            String result = sb.toString();
            // OmegaT matches protected parts by text, longest first; claim them in the same way
            for (String whole : wholeTexts) {
                for (int at = result.indexOf(whole); at >= 0; at = result.indexOf(whole, at + 1)) {
                    int end = at + whole.length();
                    if (overlaps(claimed, at, end)) {
                        continue;
                    }
                    claimed.add(new int[] {at, end});
                    starts.add(at);
                    ends.add(end);
                }
            }
            return new Restored(result, toArray(starts), toArray(ends));
        }

        private static boolean overlaps(List<int[]> ranges, int start, int end) {
            for (int[] r : ranges) {
                if (start < r[1] && r[0] < end) {
                    return true;
                }
            }
            return false;
        }

        private static int[] toArray(List<Integer> list) {
            return list.stream().mapToInt(Integer::intValue).toArray();
        }

        /**
         * Converts the markup of an existing translation (msgstr) into the tags of this segment. Markup with the
         * same opening and closing strings as markup of the source gets its tags, in order of appearance; other
         * markup stays as text.
         *
         * @param translation the translation from the file, may be null
         */
        String toTags(String translation) {
            if (translation == null || pairs.isEmpty()) {
                return translation;
            }
            boolean[] used = new boolean[pairs.size()];
            List<Replacement> replacements = new ArrayList<>();
            for (MarkupSpan span : protector.find(translation)) {
                if (!span.isTranslatableContent()) {
                    continue;
                }
                String prefix = span.prefix(translation);
                String suffix = span.suffix(translation);
                for (int i = 0; i < pairs.size(); i++) {
                    TagPair pair = pairs.get(i);
                    if (!used[i] && pair.openOriginal.equals(prefix) && pair.closeOriginal.equals(suffix)) {
                        used[i] = true;
                        replacements.add(new Replacement(span.getStart(), span.getContentStart(), pair.open));
                        replacements.add(new Replacement(span.getContentEnd(), span.getEnd(), pair.close));
                        break;
                    }
                }
            }
            return Replacement.apply(translation, replacements);
        }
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

    /** A translation with its markup put back, and where the markup is. */
    static final class Restored {
        private final String text;
        private final int[] starts;
        private final int[] ends;

        Restored(String text, int[] starts, int[] ends) {
            this.text = text;
            this.starts = starts;
            this.ends = ends;
        }

        /** The translation with markup, or null when there is no translation. */
        String getText() {
            return text;
        }

        /** Whether markup touches CJK text without {@code "\ "}; see {@link CjkBoundary}. */
        boolean needsCjkFix() {
            return text != null && CjkBoundary.needsFix(text, starts, ends);
        }

        /** The translation with {@code "\ "} where markup touches CJK text; see {@link CjkBoundary}. */
        String fixCjkBoundary() {
            return text == null ? null : CjkBoundary.fix(text, starts, ends);
        }
    }

    /**
     * Value of {@code org.omegat.util.StaticUtils.TAG_REPLACEMENT}, which OmegaT's XML filters use for the
     * uniqueness and match calculation of their tags. Kept here because StaticUtils is not among the OmegaT classes
     * this plugin uses.
     */
    private static final String TAG_REPLACEMENT = "\b";

    /**
     * Makes the protected part of an OmegaT tag. Like the tags of OmegaT's XML filters, a tag does not count in
     * uniqueness and match calculation; its word count follows the "count custom tags" setting.
     */
    private static ProtectedPart toTagPart(String tag, String original) {
        ProtectedPart part = toProtectedPart(tag, original);
        part.setReplacementUniquenessCalculation(TAG_REPLACEMENT);
        part.setReplacementMatchCalculation(TAG_REPLACEMENT);
        return part;
    }

    /** Text of the tooltip of the tag. */
    private String details(String text, MarkupSpan span) {
        if (syntax == MarkupSyntax.MYST) {
            return mystDetails(text, span);
        }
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

    /** Text of the tooltip of a MyST tag. */
    private static String mystDetails(String text, MarkupSpan span) {
        switch (span.getKind()) {
            case LITERAL:
                return SphinxPoStrings.getString("MYST_DETAILS_CODE");
            case ROLE:
                return SphinxPoStrings.getString("MYST_DETAILS_ROLE", "{" + span.getRole() + "}");
            case HYPERLINK_REFERENCE:
                return SphinxPoStrings.getString("MYST_DETAILS_LINK");
            case IMAGE:
                return SphinxPoStrings.getString("MYST_DETAILS_IMAGE");
            case AUTOLINK:
                return SphinxPoStrings.getString("MYST_DETAILS_AUTOLINK");
            case FOOTNOTE_REFERENCE:
                return SphinxPoStrings.getString("MYST_DETAILS_FOOTNOTE");
            case HTML:
                return SphinxPoStrings.getString("MYST_DETAILS_HTML");
            case ATTRIBUTES:
                return SphinxPoStrings.getString("MYST_DETAILS_ATTRIBUTES");
            case MATH:
                return SphinxPoStrings.getString("MYST_DETAILS_MATH");
            default:
                return span.text(text);
        }
    }
}
