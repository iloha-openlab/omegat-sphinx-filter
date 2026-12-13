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
package tokyo.northside.omegat.filters.sphinxpo.myst;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tokyo.northside.omegat.filters.sphinxpo.markup.InlineMarkupProtector;
import tokyo.northside.omegat.filters.sphinxpo.markup.MarkupSpan;
import tokyo.northside.omegat.filters.sphinxpo.markup.RoleSet;

/**
 * Finds MyST (Markdown) inline markup as written in Sphinx documents with myst-parser or myst-nb.
 *
 * <p>Recognition follows the inline rules of CommonMark 0.31.2 (https://spec.commonmark.org/0.31.2/), as markdown-it,
 * the parser of myst-parser, implements them, and the MyST extensions:
 *
 * <ul>
 *   <li>protected as a whole: code spans, non-translatable roles ({@code {class}`x`}), autolinks, footnote
 *       references ({@code [^name]}), raw HTML tags without text, attributes ({@code {.class #id}}, extension
 *       {@code attrs_inline}) and, when enabled, math ({@code $x$}, extension {@code dollarmath});
 *   <li>translatable content with protected prefix/suffix: translatable roles, the explicit title of
 *       non-translatable cross-reference roles ({@code {ref}`Text <label>`}), inline links and full reference links
 *       ({@code [text](url)}, {@code [text][label]}), images ({@code ![alt](url)}), bracketed spans ({@code
 *       [text]{.class}}), raw HTML elements with text ({@code <a href="#x">text</a>}), strong and emphasis.
 * </ul>
 *
 * <p>Markup may nest: code or emphasis inside the text of a link, a link inside strong text. A nested span always lies
 * within the content of the outer span. Collapsed and shortcut reference links ({@code [text][]}, {@code [text]})
 * are not reported, because without the link definitions they cannot be told from text in brackets. When the text is
 * not clearly markup, nothing is reported.
 *
 * <p>Instances are immutable and thread-safe.
 */
public final class MystInlineMarkupProtector implements InlineMarkupProtector {

    /** myst_role: {@code ^\{([a-zA-Z0-9\_\-\+\:]{1,36})\}} directly followed by a code span. */
    private static final Pattern ROLE = Pattern.compile("\\{([a-zA-Z0-9_\\-+:]{1,36})\\}(?=`)");

    /** CM 6.5: URI autolink. */
    private static final Pattern URI_AUTOLINK = Pattern.compile("<[A-Za-z][A-Za-z0-9+.\\-]{1,31}:[^\\x00-\\x20<>]*>");

    /** CM 6.5: email autolink. */
    private static final Pattern EMAIL_AUTOLINK = Pattern.compile("<[a-zA-Z0-9.!#$%&'*+/=?^_`{|}~\\-]+@[a-zA-Z0-9]"
            + "(?:[a-zA-Z0-9\\-]{0,61}[a-zA-Z0-9])?(?:\\.[a-zA-Z0-9](?:[a-zA-Z0-9\\-]{0,61}[a-zA-Z0-9])?)*>");

    private static final String TAG_NAME = "([A-Za-z][A-Za-z0-9\\-]*)";
    private static final String ATTRIBUTE =
            "(?:\\s+[a-zA-Z_:][a-zA-Z0-9_.:\\-]*" + "(?:\\s*=\\s*(?:[^\\s\"'=<>`\\x00-\\x20]+|'[^']*'|\"[^\"]*\"))?)";

    /** CM 6.6: open tag. */
    private static final Pattern OPEN_TAG = Pattern.compile("<" + TAG_NAME + ATTRIBUTE + "*\\s*(/?)>");

    /** CM 6.6: closing tag. */
    private static final Pattern CLOSING_TAG = Pattern.compile("</" + TAG_NAME + "\\s*>");

    /** CM 6.6: HTML comment. */
    private static final Pattern COMMENT = Pattern.compile("<!-->|<!--->|<!--[\\s\\S]*?-->");

    /** HTML void elements, which have no closing tag. */
    private static final Set<String> VOID_ELEMENTS = new HashSet<>(Arrays.asList(
            "area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "source", "track", "wbr"));

    /** markdown-it-footnote: {@code [^label]}, the label without whitespace. */
    private static final Pattern FOOTNOTE_REFERENCE = Pattern.compile("\\[\\^([^\\]\\s]+)\\]");

    /** attrs_inline: {@code {#id .class key=value}} with at least one attribute. */
    private static final Pattern ATTRIBUTES = Pattern.compile("\\{[ \\t]*(?:(?:[.#][A-Za-z0-9_:\\-]+"
            + "|[A-Za-z0-9_:\\-]+=(?:\"[^\"\\n]*\"|'[^'\\n]*'|[^\\s\"'}]+))[ \\t]*)+\\}");

    private static final String ASCII_PUNCTUATION = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~";

    private final RoleSet roles;
    private final boolean dollarMath;

    /** Default roles, no {@code dollarmath}. */
    public MystInlineMarkupProtector() {
        this(new RoleSet(), false);
    }

    /**
     * @param roles the roles not to translate, shared with reStructuredText
     * @param dollarMath whether the MyST extension {@code dollarmath} is enabled, so that {@code $x$} is math. As
     *     myst-parser by default ({@code dmath_allow_space}, {@code dmath_allow_digits}), any text between two
     *     dollars is math then.
     */
    public MystInlineMarkupProtector(RoleSet roles, boolean dollarMath) {
        this.roles = roles;
        this.dollarMath = dollarMath;
    }

    public RoleSet getRoles() {
        return roles;
    }

    public boolean isDollarMath() {
        return dollarMath;
    }

    @Override
    public List<MarkupSpan> find(String text) {
        return new Parser(text).parse();
    }

    // ------------------------------------------------------------------ parser

    /** Parsing state of one text. */
    private final class Parser {
        private final String text;
        private final int n;
        private final List<MarkupSpan> spans = new ArrayList<>();
        private final List<Delimiter> delimiters = new ArrayList<>();
        private final List<Bracket> brackets = new ArrayList<>();
        private final List<Tag> tags = new ArrayList<>();

        Parser(String text) {
            this.text = text;
            this.n = text.length();
        }

        List<MarkupSpan> parse() {
            int i = 0;
            while (i < n) {
                char c = text.charAt(i);
                switch (c) {
                    case '\\':
                        // CM 2.4: a backslash escapes ASCII punctuation, otherwise it is a backslash
                        i += i + 1 < n && isAsciiPunctuation(text.charAt(i + 1)) ? 2 : 1;
                        break;
                    case '`':
                        i = codeSpan(i);
                        break;
                    case '{':
                        i = role(i);
                        break;
                    case '<':
                        i = angle(i);
                        break;
                    case '$':
                        i = dollarMath ? math(i) : i + 1;
                        break;
                    case '!':
                        if (i + 1 < n && text.charAt(i + 1) == '[') {
                            brackets.add(new Bracket(i, true, delimiters.size()));
                            i += 2;
                        } else {
                            i++;
                        }
                        break;
                    case '[':
                        i = openBracket(i);
                        break;
                    case ']':
                        i = closeBracket(i);
                        break;
                    case '*':
                    case '_':
                        i = delimiterRun(i);
                        break;
                    default:
                        i++;
                }
            }
            processEmphasis(0);
            pairTags();
            return nested(spans);
        }

        // -------------------------------------------------------------- code spans and roles

        /** CM 6.1: end of the code span opened by the backtick string at {@code i}, or -1 when not closed. */
        private int codeSpanEnd(int i) {
            int open = runLength(i, '`');
            int k = i + open;
            while (k < n) {
                if (text.charAt(k) != '`') {
                    k++;
                    continue;
                }
                int close = runLength(k, '`');
                if (close == open) {
                    return k + close;
                }
                k += close;
            }
            return -1;
        }

        private int codeSpan(int i) {
            int open = runLength(i, '`');
            int end = codeSpanEnd(i);
            if (end < 0) {
                // the backtick string is text
                return i + open;
            }
            spans.add(new MarkupSpan(i, end, i + open, end - open, MarkupSpan.Kind.LITERAL, false, null, null));
            return attributes(end);
        }

        /** MyST role {@code {name}`content`}. */
        private int role(int i) {
            Matcher m = ROLE.matcher(text).region(i, n);
            if (!m.lookingAt()) {
                return i + 1;
            }
            int quote = m.end();
            int end = codeSpanEnd(quote);
            int open = runLength(quote, '`');
            // myst_role: the content is one line and not empty
            if (end < 0 || text.substring(quote, end).indexOf('\n') >= 0 || end - open <= quote + open) {
                return i + 1;
            }
            spans.add(roles.classify(text, i, end, quote + open, end - open, m.group(1)));
            return end;
        }

        // -------------------------------------------------------------- autolinks, raw HTML, math, footnotes

        private int angle(int i) {
            for (Pattern p : new Pattern[] {URI_AUTOLINK, EMAIL_AUTOLINK}) {
                Matcher m = p.matcher(text).region(i, n);
                if (m.lookingAt()) {
                    spans.add(new MarkupSpan(
                            i,
                            m.end(),
                            i + 1,
                            m.end() - 1,
                            MarkupSpan.Kind.AUTOLINK,
                            false,
                            null,
                            text.substring(i + 1, m.end() - 1)));
                    return m.end();
                }
            }
            Matcher m = COMMENT.matcher(text).region(i, n);
            if (m.lookingAt()) {
                tags.add(new Tag(i, m.end(), null, Tag.Type.ALONE));
                return m.end();
            }
            m = CLOSING_TAG.matcher(text).region(i, n);
            if (m.lookingAt()) {
                tags.add(new Tag(i, m.end(), m.group(1).toLowerCase(Locale.ROOT), Tag.Type.CLOSE));
                return m.end();
            }
            m = OPEN_TAG.matcher(text).region(i, n);
            if (m.lookingAt()) {
                String name = m.group(1).toLowerCase(Locale.ROOT);
                boolean alone = !m.group(2).isEmpty() || VOID_ELEMENTS.contains(name);
                tags.add(new Tag(i, m.end(), name, alone ? Tag.Type.ALONE : Tag.Type.OPEN));
                return m.end();
            }
            return i + 1;
        }

        /** dollarmath: {@code $math$}, escaped dollars do not count. */
        private int math(int i) {
            for (int k = text.indexOf('$', i + 1); k >= 0; k = text.indexOf('$', k + 1)) {
                if (isEscaped(k)) {
                    continue;
                }
                if (k == i + 1) {
                    return i + 1; // empty
                }
                spans.add(new MarkupSpan(i, k + 1, i + 1, k, MarkupSpan.Kind.MATH, false, null, null));
                return k + 1;
            }
            return i + 1;
        }

        private int openBracket(int i) {
            Matcher m = FOOTNOTE_REFERENCE.matcher(text).region(i, n);
            if (m.lookingAt()) {
                spans.add(new MarkupSpan(
                        i, m.end(), i + 2, m.end() - 1, MarkupSpan.Kind.FOOTNOTE_REFERENCE, false, null, m.group(1)));
                return m.end();
            }
            brackets.add(new Bracket(i, false, delimiters.size()));
            return i + 1;
        }

        // -------------------------------------------------------------- links (CM 6.3, 6.4)

        private int closeBracket(int i) {
            if (brackets.isEmpty()) {
                return i + 1;
            }
            Bracket opener = brackets.remove(brackets.size() - 1);
            if (!opener.active) {
                return i + 1;
            }
            MarkupSpan.Kind kind = opener.image ? MarkupSpan.Kind.IMAGE : MarkupSpan.Kind.HYPERLINK_REFERENCE;
            int end = -1;
            String target = null;
            if (i + 1 < n && text.charAt(i + 1) == '(') {
                end = inlineLinkEnd(i + 2);
                if (end > 0) {
                    target = text.substring(i + 2, end - 1).trim();
                }
            } else if (i + 1 < n && text.charAt(i + 1) == '[') {
                end = referenceLabelEnd(i + 1);
                if (end > 0) {
                    target = text.substring(i + 2, end - 1);
                }
            } else if (!opener.image) {
                Matcher m = ATTRIBUTES.matcher(text).region(i + 1, n);
                if (m.lookingAt()) {
                    end = m.end();
                    kind = MarkupSpan.Kind.ATTRIBUTES;
                }
            }
            if (end < 0) {
                return i + 1;
            }
            // CM 6.3: emphasis inside the link text is processed apart from the text outside
            processEmphasis(opener.delimiterIndex);
            int contentStart = opener.position + (opener.image ? 2 : 1);
            boolean translatable = i > contentStart;
            spans.add(new MarkupSpan(
                    opener.position,
                    end,
                    contentStart,
                    translatable ? i : contentStart,
                    kind,
                    translatable,
                    null,
                    target));
            if (kind == MarkupSpan.Kind.HYPERLINK_REFERENCE) {
                // CM 6.3: links may not contain other links
                for (Bracket b : brackets) {
                    if (!b.image) {
                        b.active = false;
                    }
                }
            }
            return kind == MarkupSpan.Kind.ATTRIBUTES ? end : attributes(end);
        }

        /**
         * CM 6.3: end of {@code (destination "title")} of an inline link, after the closing parenthesis, or -1.
         *
         * @param p position after the opening parenthesis
         */
        private int inlineLinkEnd(int p) {
            p = skipSpaces(p);
            if (p < n && text.charAt(p) == '<') {
                int k = p + 1;
                while (k < n && text.charAt(k) != '>') {
                    char c = text.charAt(k);
                    if (c == '\n' || c == '<') {
                        return -1;
                    }
                    k += c == '\\' && k + 1 < n ? 2 : 1;
                }
                if (k >= n) {
                    return -1;
                }
                p = k + 1;
            } else {
                int depth = 0;
                while (p < n) {
                    char c = text.charAt(p);
                    if (c == '\\' && p + 1 < n && isAsciiPunctuation(text.charAt(p + 1))) {
                        p += 2;
                        continue;
                    }
                    if (c <= ' ') {
                        break;
                    }
                    if (c == '(') {
                        depth++;
                    } else if (c == ')') {
                        if (depth == 0) {
                            break;
                        }
                        depth--;
                    }
                    p++;
                }
                if (depth != 0) {
                    return -1;
                }
            }
            int q = skipSpaces(p);
            if (q > p && q < n && "\"'(".indexOf(text.charAt(q)) >= 0) {
                char close = text.charAt(q) == '(' ? ')' : text.charAt(q);
                int k = q + 1;
                while (k < n && text.charAt(k) != close) {
                    if (close == ')' && text.charAt(k) == '(') {
                        return -1;
                    }
                    k += text.charAt(k) == '\\' && k + 1 < n ? 2 : 1;
                }
                if (k >= n) {
                    return -1;
                }
                q = skipSpaces(k + 1);
            }
            return q < n && text.charAt(q) == ')' ? q + 1 : -1;
        }

        /** CM 6.3 (spaces, tabs and up to one line ending). */
        private int skipSpaces(int p) {
            boolean newline = false;
            while (p < n) {
                char c = text.charAt(p);
                if (c == '\n') {
                    if (newline) {
                        break;
                    }
                    newline = true;
                } else if (c != ' ' && c != '\t') {
                    break;
                }
                p++;
            }
            return p;
        }

        /** CM 4.7: end of a non-blank link label {@code [label]} starting at {@code p}, or -1. */
        private int referenceLabelEnd(int p) {
            int k = p + 1;
            while (k < n && text.charAt(k) != ']') {
                char c = text.charAt(k);
                if (c == '[') {
                    return -1;
                }
                k += c == '\\' && k + 1 < n ? 2 : 1;
            }
            if (k >= n || k - p - 1 > 999 || text.substring(p + 1, k).trim().isEmpty()) {
                return -1;
            }
            return k + 1;
        }

        /** attrs_inline: {@code {.class}} right after inline markup ending at {@code end}. */
        private int attributes(int end) {
            Matcher m = ATTRIBUTES.matcher(text).region(end, n);
            if (m.lookingAt()) {
                spans.add(new MarkupSpan(
                        end, m.end(), end + 1, m.end() - 1, MarkupSpan.Kind.ATTRIBUTES, false, null, null));
                return m.end();
            }
            return end;
        }

        // -------------------------------------------------------------- emphasis (CM 6.2)

        private int delimiterRun(int i) {
            char c = text.charAt(i);
            int length = runLength(i, c);
            int before = i == 0 ? ' ' : text.codePointBefore(i);
            int after = i + length >= n ? ' ' : text.codePointAt(i + length);
            boolean left =
                    !isWhitespace(after) && (!isPunctuation(after) || isWhitespace(before) || isPunctuation(before));
            boolean right =
                    !isWhitespace(before) && (!isPunctuation(before) || isWhitespace(after) || isPunctuation(after));
            boolean canOpen;
            boolean canClose;
            if (c == '*') {
                canOpen = left;
                canClose = right;
            } else {
                canOpen = left && (!right || isPunctuation(before));
                canClose = right && (!left || isPunctuation(after));
            }
            if (canOpen || canClose) {
                delimiters.add(new Delimiter(c, i, length, canOpen, canClose));
            }
            return i + length;
        }

        /** CM "process emphasis" for the delimiters from {@code bottom}; they are removed afterwards. */
        private void processEmphasis(int bottom) {
            for (int ci = bottom; ci < delimiters.size(); ci++) {
                Delimiter closer = delimiters.get(ci);
                if (!closer.active || !closer.canClose) {
                    continue;
                }
                while (closer.count() > 0) {
                    int oi = ci - 1;
                    for (; oi >= bottom; oi--) {
                        Delimiter o = delimiters.get(oi);
                        if (o.active && o.c == closer.c && o.canOpen && o.count() > 0 && !isOddMatch(o, closer)) {
                            break;
                        }
                    }
                    if (oi < bottom) {
                        break;
                    }
                    Delimiter opener = delimiters.get(oi);
                    int use = opener.count() >= 2 && closer.count() >= 2 ? 2 : 1;
                    spans.add(new MarkupSpan(
                            opener.hi - use,
                            closer.lo + use,
                            opener.hi,
                            closer.lo,
                            use == 2 ? MarkupSpan.Kind.STRONG : MarkupSpan.Kind.EMPHASIS,
                            true,
                            null,
                            null));
                    opener.hi -= use;
                    closer.lo += use;
                    for (int k = oi + 1; k < ci; k++) {
                        delimiters.get(k).active = false;
                    }
                    if (opener.count() == 0) {
                        opener.active = false;
                    }
                }
                if (closer.count() == 0) {
                    closer.active = false;
                }
            }
            for (int k = bottom; k < delimiters.size(); k++) {
                delimiters.get(k).active = false;
            }
        }

        /** CM 6.2, rule 9 and 10 ("multiple of 3"). */
        private boolean isOddMatch(Delimiter opener, Delimiter closer) {
            return (opener.canClose || closer.canOpen)
                    && (opener.length + closer.length) % 3 == 0
                    && !(opener.length % 3 == 0 && closer.length % 3 == 0);
        }

        // -------------------------------------------------------------- raw HTML elements

        /** Pairs open and closing tags into elements; other tags are protected alone. */
        private void pairTags() {
            List<Tag> open = new ArrayList<>();
            for (Tag tag : tags) {
                switch (tag.type) {
                    case OPEN:
                        open.add(tag);
                        break;
                    case CLOSE:
                        int k = open.size() - 1;
                        while (k >= 0 && !open.get(k).name.equals(tag.name)) {
                            k--;
                        }
                        if (k < 0) {
                            alone(tag);
                            break;
                        }
                        for (Tag unclosed : open.subList(k + 1, open.size())) {
                            alone(unclosed);
                        }
                        Tag start = open.get(k);
                        open.subList(k, open.size()).clear();
                        element(start, tag);
                        break;
                    default:
                        alone(tag);
                }
            }
            for (Tag unclosed : open) {
                alone(unclosed);
            }
        }

        private void alone(Tag tag) {
            spans.add(new MarkupSpan(
                    tag.start, tag.end, tag.start, tag.end, MarkupSpan.Kind.HTML, false, tag.name, null));
        }

        private void element(Tag open, Tag close) {
            boolean translatable = !text.substring(open.end, close.start).trim().isEmpty();
            MarkupSpan span = translatable
                    ? new MarkupSpan(
                            open.start, close.end, open.end, close.start, MarkupSpan.Kind.HTML, true, open.name, null)
                    : new MarkupSpan(
                            open.start, close.end, open.end, close.start, MarkupSpan.Kind.HTML, false, open.name, null);
            for (MarkupSpan other : spans) {
                if (!fits(span, other) || (!translatable && within(other, span))) {
                    // the element crosses other markup: protect its tags alone
                    alone(open);
                    alone(close);
                    return;
                }
            }
            spans.add(span);
        }

        // -------------------------------------------------------------- helpers

        private int runLength(int i, char c) {
            int k = i;
            while (k < n && text.charAt(k) == c) {
                k++;
            }
            return k - i;
        }

        private boolean isEscaped(int i) {
            int count = 0;
            for (int k = i - 1; k >= 0 && text.charAt(k) == '\\'; k--) {
                count++;
            }
            return count % 2 == 1;
        }
    }

    /**
     * Orders the spans, outer first, and drops those that overlap other markup partially or lie in markup that is
     * protected as a whole: such text is not clearly markup.
     */
    private static List<MarkupSpan> nested(List<MarkupSpan> spans) {
        List<MarkupSpan> sorted = new ArrayList<>(spans);
        sorted.sort(Comparator.comparingInt(MarkupSpan::getStart)
                .thenComparing(Comparator.comparingInt(MarkupSpan::getEnd).reversed()));
        List<MarkupSpan> result = new ArrayList<>(sorted.size());
        for (MarkupSpan span : sorted) {
            boolean ok = true;
            for (MarkupSpan kept : result) {
                if (!fits(span, kept)) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                result.add(span);
            }
        }
        return result;
    }

    /** Whether two spans are apart, or one lies in the translatable content of the other. */
    private static boolean fits(MarkupSpan a, MarkupSpan b) {
        if (a.getEnd() <= b.getStart() || b.getEnd() <= a.getStart()) {
            return true;
        }
        return (b.isTranslatableContent() && within(a, b)) || (a.isTranslatableContent() && within(b, a));
    }

    /** Whether {@code inner} lies in the content of {@code outer}. */
    private static boolean within(MarkupSpan inner, MarkupSpan outer) {
        return inner.getStart() >= outer.getContentStart() && inner.getEnd() <= outer.getContentEnd();
    }

    private static boolean isAsciiPunctuation(int c) {
        return c < 128 && ASCII_PUNCTUATION.indexOf(c) >= 0;
    }

    /** CM 2.1 Unicode whitespace character, as markdown-it. */
    private static boolean isWhitespace(int cp) {
        return (cp >= 0x09 && cp <= 0x0d) || Character.getType(cp) == Character.SPACE_SEPARATOR;
    }

    /** CM 2.1 Unicode punctuation character, as markdown-it: ASCII punctuation or general category P. */
    private static boolean isPunctuation(int cp) {
        if (isAsciiPunctuation(cp)) {
            return true;
        }
        switch (Character.getType(cp)) {
            case Character.CONNECTOR_PUNCTUATION:
            case Character.DASH_PUNCTUATION:
            case Character.START_PUNCTUATION:
            case Character.END_PUNCTUATION:
            case Character.INITIAL_QUOTE_PUNCTUATION:
            case Character.FINAL_QUOTE_PUNCTUATION:
            case Character.OTHER_PUNCTUATION:
                return true;
            default:
                return false;
        }
    }

    /** A {@code [} or {@code ![} that may open a link or an image. */
    private static final class Bracket {
        final int position;
        final boolean image;
        final int delimiterIndex;
        boolean active = true;

        Bracket(int position, boolean image, int delimiterIndex) {
            this.position = position;
            this.image = image;
            this.delimiterIndex = delimiterIndex;
        }
    }

    /** A run of {@code *} or {@code _}; {@code [lo, hi)} are the characters not used yet. */
    private static final class Delimiter {
        final char c;
        final int length;
        final boolean canOpen;
        final boolean canClose;
        int lo;
        int hi;
        boolean active = true;

        Delimiter(char c, int start, int length, boolean canOpen, boolean canClose) {
            this.c = c;
            this.length = length;
            this.canOpen = canOpen;
            this.canClose = canClose;
            this.lo = start;
            this.hi = start + length;
        }

        int count() {
            return hi - lo;
        }
    }

    /** A raw HTML tag. */
    private static final class Tag {
        enum Type {
            OPEN,
            CLOSE,
            /** void element, self-closing tag or comment */
            ALONE
        }

        final int start;
        final int end;
        /** tag name in lower case; null for a comment */
        final String name;

        final Type type;

        Tag(int start, int end, String name, Type type) {
            this.start = start;
            this.end = end;
            this.name = name;
            this.type = type;
        }
    }
}
