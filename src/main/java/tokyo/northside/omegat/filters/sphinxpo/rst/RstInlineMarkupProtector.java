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
package tokyo.northside.omegat.filters.sphinxpo.rst;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds reStructuredText inline markup as written in Sphinx documents.
 *
 * <p>Recognition follows the "inline markup recognition rules" of the reStructuredText specification
 * (https://docutils.sourceforge.io/docs/ref/rst/restructuredtext.html#inline-markup-recognition-rules) with the
 * default setting {@code character-level-inline-markup = False}. Rule numbers in the comments refer to that list.
 * When the text is not clearly markup, nothing is reported: leaving markup translatable is safer than making text
 * untranslatable.
 *
 * <p>The markup is classified as:
 *
 * <ul>
 *   <li>protected as a whole: inline literals, roles listed as non-translatable, interpreted text with the default
 *       role (unless configured as translatable), named hyperlink references, substitution references, footnote and
 *       citation references;
 *   <li>translatable content with protected prefix/suffix: other roles, the explicit title of non-translatable
 *       cross-reference roles ({@code :ref:`Text <label>`}), hyperlinks with an embedded URI or alias, anonymous
 *       hyperlinks, strong and emphasis.
 * </ul>
 *
 * <p>Not reported: inline internal targets ({@code _`target`}, consumed so that nothing inside is reported), simple
 * reference names ({@code word_}, consumed but left as text) and standalone hyperlinks (left as text).
 *
 * <p>Instances are immutable and thread-safe.
 */
public final class RstInlineMarkupProtector implements InlineMarkupProtector {

    /** How to treat interpreted text without a role ({@code `text`}). */
    public enum DefaultRole {
        /** Protect the whole interpreted text. */
        PROTECT,
        /** Protect the backquotes, translate the text. */
        TRANSLATE
    }

    /**
     * Roles whose content is not translated, by default, as a comma separated list in the order to show to users.
     *
     * <p>Besides Sphinx's reference roles, it holds the roles for code and objects of the standard (Python) domain
     * and {@code *:*}, which matches every role with an explicit domain ({@code :py:func:}, {@code :c:macro:}).
     */
    public static final String DEFAULT_NON_TRANSLATABLE_ROLES_LIST = "ref,doc,numref,kbd,file,envvar,option,program,"
            + "term,abbr,download,math,class,func,meth,attr,mod,data,const,exc,obj,samp,command,code,*:*";

    /** {@link #DEFAULT_NON_TRANSLATABLE_ROLES_LIST} as a set. */
    public static final Set<String> DEFAULT_NON_TRANSLATABLE_ROLES =
            Collections.unmodifiableSet(parseRoleList(DEFAULT_NON_TRANSLATABLE_ROLES_LIST));

    /**
     * Sphinx cross-reference roles that accept an explicit title, {@code :ref:`Title <target>`}. When such a role is
     * non-translatable, the title is still translated. Roles with a domain ({@code py:func}) are cross-reference roles
     * as well.
     *
     * <p>A fixed list chosen from Sphinx's XRefRole-based roles.
     */
    static final Set<String> EXPLICIT_TITLE_ROLES = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList("ref", "doc", "numref", "term", "download", "keyword", "option", "envvar", "token", "any")));

    /** Simple reference name: alphanumerics plus isolated internal hyphens, underscores, periods, colons, pluses. */
    private static final String SIMPLE_NAME = "(?:(?!_)\\w)+(?:[-._+:](?:(?!_)\\w)+)*";

    private static final Pattern ROLE_PREFIX =
            Pattern.compile(":(" + SIMPLE_NAME + "):`(?!`)", Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern ROLE_SUFFIX =
            Pattern.compile(":(" + SIMPLE_NAME + "):", Pattern.UNICODE_CHARACTER_CLASS);

    /** Simple hyperlink reference {@code word_} or {@code word__}. */
    private static final Pattern SIMPLE_REFERENCE =
            Pattern.compile(SIMPLE_NAME + "__?", Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern FOOTNOTE_REFERENCE = Pattern.compile(
            "\\[([0-9]+|#(?:" + SIMPLE_NAME + ")?|\\*|(" + SIMPLE_NAME + "))\\]_", Pattern.UNICODE_CHARACTER_CLASS);

    /** docutils: an embedded URI or alias must be preceded by whitespace or start the reference text. */
    private static final Pattern EMBEDDED_LINK =
            Pattern.compile("(?:\\s+|^)<(?!\\s)([^<>]+)(?<!\\s)>$", Pattern.DOTALL);

    /** Sphinx {@code explicit_title_re}: {@code ^(.+?)\s*(?<!\x00)<(.*?)>$}. */
    private static final Pattern EXPLICIT_TITLE = Pattern.compile("^(.+?)\\s*(?<!\\\\)<(.*?)>$", Pattern.DOTALL);

    private final Set<String> nonTranslatableRoles;
    private final Set<String> exactRoles;
    private final List<Pattern> wildcardRoles;
    private final DefaultRole defaultRole;

    /** Uses {@link #DEFAULT_NON_TRANSLATABLE_ROLES} and protects interpreted text with the default role. */
    public RstInlineMarkupProtector() {
        this(DEFAULT_NON_TRANSLATABLE_ROLES, DefaultRole.PROTECT);
    }

    /**
     * @param nonTranslatableRoles role names whose content is not translated; compared case-insensitively. A name
     *     may contain {@code *}, which matches any characters: {@code py:*}, {@code *:*}.
     * @param defaultRole how to treat interpreted text without a role
     */
    public RstInlineMarkupProtector(Collection<String> nonTranslatableRoles, DefaultRole defaultRole) {
        Set<String> roles = new HashSet<>();
        Set<String> exact = new HashSet<>();
        List<Pattern> wildcards = new ArrayList<>();
        for (String r : nonTranslatableRoles) {
            String name = r.toLowerCase(Locale.ROOT);
            roles.add(name);
            if (name.indexOf('*') >= 0) {
                wildcards.add(Pattern.compile(globToRegex(name)));
            } else {
                exact.add(name);
            }
        }
        this.nonTranslatableRoles = Collections.unmodifiableSet(roles);
        this.exactRoles = exact;
        this.wildcardRoles = wildcards;
        this.defaultRole = defaultRole == null ? DefaultRole.PROTECT : defaultRole;
    }

    private static String globToRegex(String glob) {
        StringBuilder regex = new StringBuilder();
        int from = 0;
        for (int k = glob.indexOf('*'); k >= 0; k = glob.indexOf('*', from)) {
            regex.append(Pattern.quote(glob.substring(from, k))).append(".*");
            from = k + 1;
        }
        return regex.append(Pattern.quote(glob.substring(from))).toString();
    }

    /** Whether the content of a role (name in lower case) is not translated. */
    boolean isNonTranslatableRole(String name) {
        if (exactRoles.contains(name)) {
            return true;
        }
        for (Pattern p : wildcardRoles) {
            if (p.matcher(name).matches()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Parses a comma separated list of role names, as stored in a filter option.
     *
     * @param list comma separated names, may be null
     * @return names in lower case, without blanks and empty items
     */
    public static Set<String> parseRoleList(String list) {
        Set<String> roles = new HashSet<>();
        if (list != null) {
            for (String r : list.split(",")) {
                String name = r.trim().toLowerCase(Locale.ROOT);
                if (!name.isEmpty()) {
                    roles.add(name);
                }
            }
        }
        return roles;
    }

    public Set<String> getNonTranslatableRoles() {
        return nonTranslatableRoles;
    }

    public DefaultRole getDefaultRole() {
        return defaultRole;
    }

    @Override
    public List<MarkupSpan> find(String text) {
        List<MarkupSpan> spans = new ArrayList<>();
        int i = 0;
        int n = text.length();
        // docutils parses the rest of the text again after each construct (and after each start-string without
        // end-string), so a start-string right there counts as starting a text block for rule 6.
        int boundary = 0;
        while (i < n) {
            int next = i + 1;
            char c = text.charAt(i);
            boolean candidate = isStartCandidate(c) || Character.isLetterOrDigit(c);
            if (candidate && (i == boundary || isStartAllowed(text, i))) {
                Match m = matchAt(text, i);
                if (m != null) {
                    if (m.span != null) {
                        spans.add(m.span);
                    }
                    next = m.next;
                    boundary = m.next;
                }
            }
            i = next;
        }
        return spans;
    }

    // ------------------------------------------------------------------ matching

    /** Result of trying markup at a position: the span (null if none) and where to continue. */
    private static final class Match {
        final MarkupSpan span;
        final int next;

        Match(MarkupSpan span, int next) {
            this.span = span;
            this.next = next;
        }
    }

    private static boolean isStartCandidate(char c) {
        return c == '`' || c == '*' || c == '|' || c == '[' || c == ':' || c == '_';
    }

    /**
     * Tries markup that starts at {@code i}. Returns null when there is no start-string there; a match without span
     * when there is a start-string without a valid end-string (docutils then treats the start-string as text and goes
     * on after it).
     */
    private Match matchAt(String text, int i) {
        char c = text.charAt(i);
        switch (c) {
            case '`':
                if (text.startsWith("``", i)) {
                    return matchLiteral(text, i);
                }
                return matchInterpreted(text, i, i + 1, null);
            case '*':
                if (text.startsWith("**", i)) {
                    return matchEmphasis(text, i, "**", MarkupSpan.Kind.STRONG);
                }
                return matchEmphasis(text, i, "*", MarkupSpan.Kind.EMPHASIS);
            case '|':
                return matchSubstitution(text, i);
            case '[':
                return matchFootnote(text, i);
            case '_':
                return text.startsWith("_`", i) ? matchInlineTarget(text, i) : null;
            case ':':
                Matcher rm = ROLE_PREFIX.matcher(text).region(i, text.length());
                if (rm.lookingAt()) {
                    return matchInterpreted(text, i, rm.end(), rm.group(1));
                }
                return null;
            default:
                return Character.isLetterOrDigit(c) ? matchSimpleReference(text, i) : null;
        }
    }

    /**
     * Simple reference {@code word_} or {@code word__}. It is not reported, so it stays translatable text, but it is
     * consumed like docutils does, which matters for rule 6 of the markup right after it.
     */
    private static Match matchSimpleReference(String text, int start) {
        Matcher m = SIMPLE_REFERENCE.matcher(text).region(start, text.length());
        if (m.lookingAt() && isEndAllowed(text, m.end())) {
            return new Match(null, m.end());
        }
        return null;
    }

    private Match matchLiteral(String text, int start) {
        int contentStart = start + 2;
        if (!isValidStartString(text, start, contentStart)) {
            return null;
        }
        // rule 3: at least one character of content
        for (int k = text.indexOf("``", contentStart + 1); k >= 0; k = text.indexOf("``", k + 1)) {
            // rule 4 does not apply to the end-string of inline literals
            if (!isWhitespace(text.codePointBefore(k)) && isEndAllowed(text, k + 2)) {
                return new Match(
                        new MarkupSpan(start, k + 2, contentStart, k, MarkupSpan.Kind.LITERAL, false, null, null),
                        k + 2);
            }
        }
        return new Match(null, contentStart);
    }

    private Match matchEmphasis(String text, int start, String delimiter, MarkupSpan.Kind kind) {
        int contentStart = start + delimiter.length();
        if (!isValidStartString(text, start, contentStart)) {
            return null;
        }
        int k = -1;
        for (int c = findEnd(text, contentStart + 1, delimiter); c >= 0; c = findEnd(text, c + 1, delimiter)) {
            if (isEndAllowed(text, c + delimiter.length())) {
                k = c;
                break;
            }
        }
        if (k < 0) {
            return new Match(null, contentStart);
        }
        int end = k + delimiter.length();
        return new Match(new MarkupSpan(start, end, contentStart, k, kind, true, null, null), end);
    }

    private Match matchSubstitution(String text, int start) {
        if (text.startsWith("||", start)) {
            return null; // docutils: \|(?!\|)
        }
        int contentStart = start + 1;
        if (!isValidStartString(text, start, contentStart)) {
            return null;
        }
        for (int k = findEnd(text, contentStart + 1, "|"); k >= 0; k = findEnd(text, k + 1, "|")) {
            for (String suffix : new String[] {"__", "_", ""}) {
                int end = k + 1 + suffix.length();
                if (text.startsWith(suffix, k + 1) && isEndAllowed(text, end)) {
                    String name = text.substring(contentStart, k);
                    return new Match(
                            new MarkupSpan(
                                    start,
                                    end,
                                    contentStart,
                                    k,
                                    MarkupSpan.Kind.SUBSTITUTION_REFERENCE,
                                    false,
                                    null,
                                    name),
                            end);
                }
            }
        }
        return new Match(null, contentStart);
    }

    /**
     * Inline internal target {@code _`text`}. Its text is shown and is also the name of the target, so it is
     * neither protected nor reported as translatable; it is only consumed, so that no markup is found inside it.
     */
    private Match matchInlineTarget(String text, int start) {
        int contentStart = start + 2;
        if (!isValidStartString(text, start, contentStart)) {
            return null;
        }
        for (int k = findEnd(text, contentStart + 1, "`"); k >= 0; k = findEnd(text, k + 1, "`")) {
            if (isEndAllowed(text, k + 1)) {
                return new Match(null, k + 1);
            }
        }
        return new Match(null, contentStart);
    }

    private Match matchFootnote(String text, int start) {
        if (!isNotQuoted(text, start, start + 1)) {
            return null;
        }
        Matcher m = FOOTNOTE_REFERENCE.matcher(text).region(start, text.length());
        if (!m.lookingAt() || !isEndAllowed(text, m.end())) {
            return null;
        }
        MarkupSpan.Kind kind =
                m.group(2) != null ? MarkupSpan.Kind.CITATION_REFERENCE : MarkupSpan.Kind.FOOTNOTE_REFERENCE;
        int contentEnd = m.end() - 2;
        return new Match(new MarkupSpan(start, m.end(), start + 1, contentEnd, kind, false, null, m.group(1)), m.end());
    }

    /**
     * Interpreted text or phrase reference, with an optional role prefix.
     *
     * @param start start of the start-string (the role prefix or the backquote)
     * @param contentStart position after the backquote
     * @param prefixRole role of the prefix, or null
     */
    private Match matchInterpreted(String text, int start, int contentStart, String prefixRole) {
        if (text.startsWith("`", contentStart)) {
            return null; // "``" is an inline literal
        }
        if (!isValidStartString(text, start, contentStart)) {
            return null;
        }
        for (int k = findEnd(text, contentStart + 1, "`"); k >= 0; k = findEnd(text, k + 1, "`")) {
            int afterQuote = k + 1;
            // docutils: `(?P<suffix>(?P<role>:name:)?(?P<refend>__?)?)` followed by rule 7
            String suffixRole = null;
            int roleEnd = afterQuote;
            Matcher sm = ROLE_SUFFIX.matcher(text).region(afterQuote, text.length());
            if (sm.lookingAt()) {
                suffixRole = sm.group(1);
                roleEnd = sm.end();
            }
            int[] roleEnds = suffixRole == null ? new int[] {afterQuote} : new int[] {roleEnd, afterQuote};
            for (int re : roleEnds) {
                String role = re == afterQuote ? null : suffixRole;
                for (String refend : new String[] {"__", "_", ""}) {
                    int end = re + refend.length();
                    if (text.startsWith(refend, re) && isEndAllowed(text, end)) {
                        return new Match(classify(text, start, end, contentStart, k, prefixRole, role, refend), end);
                    }
                }
            }
        }
        return new Match(null, contentStart);
    }

    private MarkupSpan classify(
            String text,
            int start,
            int end,
            int contentStart,
            int contentEnd,
            String prefixRole,
            String suffixRole,
            String refend) {
        String content = text.substring(contentStart, contentEnd);
        if (!refend.isEmpty()) {
            if (prefixRole != null || suffixRole != null) {
                // docutils: "Mismatch: both interpreted text role and reference suffix." Leave it alone.
                return null;
            }
            return classifyReference(start, end, contentStart, contentEnd, content, refend);
        }
        String role = prefixRole != null ? prefixRole : suffixRole;
        if (prefixRole != null && suffixRole != null) {
            // docutils: "Multiple roles in interpreted text (both prefix and suffix present; only one allowed)."
            return null;
        }
        if (role == null) {
            boolean translate = defaultRole == DefaultRole.TRANSLATE;
            return new MarkupSpan(
                    start, end, contentStart, contentEnd, MarkupSpan.Kind.INTERPRETED, translate, null, null);
        }
        String name = role.toLowerCase(Locale.ROOT);
        if (!isNonTranslatableRole(name)) {
            return new MarkupSpan(start, end, contentStart, contentEnd, MarkupSpan.Kind.ROLE, true, name, null);
        }
        if (hasExplicitTitle(name)) {
            Matcher m = EXPLICIT_TITLE.matcher(content);
            if (m.matches()) {
                return new MarkupSpan(
                        start,
                        end,
                        contentStart,
                        contentStart + m.end(1),
                        MarkupSpan.Kind.ROLE,
                        true,
                        name,
                        m.group(2));
            }
        }
        return new MarkupSpan(start, end, contentStart, contentEnd, MarkupSpan.Kind.ROLE, false, name, content);
    }

    private static MarkupSpan classifyReference(
            int start, int end, int contentStart, int contentEnd, String content, String refend) {
        Matcher m = EMBEDDED_LINK.matcher(content);
        if (m.find()) {
            String target = m.group(1);
            int titleEnd = contentStart + m.start();
            boolean translatable = titleEnd > contentStart;
            return new MarkupSpan(
                    start,
                    end,
                    contentStart,
                    translatable ? titleEnd : contentEnd,
                    MarkupSpan.Kind.HYPERLINK_REFERENCE,
                    translatable,
                    null,
                    target);
        }
        if ("__".equals(refend)) {
            // anonymous reference: matched with anonymous targets by order, so the text can be translated
            return new MarkupSpan(
                    start, end, contentStart, contentEnd, MarkupSpan.Kind.HYPERLINK_REFERENCE, true, null, null);
        }
        // named reference: the text is the name of the target
        return new MarkupSpan(
                start, end, contentStart, contentEnd, MarkupSpan.Kind.HYPERLINK_REFERENCE, false, null, content);
    }

    private static boolean hasExplicitTitle(String role) {
        return EXPLICIT_TITLE_ROLES.contains(role) || role.indexOf(':') >= 0;
    }

    // ------------------------------------------------------------------ recognition rules

    /** Rules 1 and 5 at a start-string {@code [start, contentStart)}; rules 4 and 6 are checked before. */
    private static boolean isValidStartString(String text, int start, int contentStart) {
        // rule 1: followed by non-whitespace
        if (contentStart >= text.length() || isWhitespace(text.codePointAt(contentStart))) {
            return false;
        }
        return isNotQuoted(text, start, contentStart);
    }

    /** Rule 5: not enclosed in matching quotes or brackets. */
    private static boolean isNotQuoted(String text, int start, int contentStart) {
        if (start == 0 || contentStart >= text.length()) {
            return true;
        }
        return !DocutilsPunctuation.isMatchingPair(text.codePointBefore(start), text.codePointAt(contentStart));
    }

    /** Rules 4 and 6 for a start-string at {@code i}. */
    private static boolean isStartAllowed(String text, int i) {
        if (isEscaped(text, i)) {
            return false;
        }
        if (i == 0) {
            return true;
        }
        int cp = text.codePointBefore(i);
        return isWhitespace(cp) || DocutilsPunctuation.isStartPreceding(cp);
    }

    /** Rule 7 for an end-string that ends just before {@code i}. */
    private static boolean isEndAllowed(String text, int i) {
        if (i >= text.length()) {
            return true;
        }
        int cp = text.codePointAt(i);
        return isWhitespace(cp) || DocutilsPunctuation.isEndFollowing(cp);
    }

    /**
     * The first end-string candidate at or after {@code from} that is preceded by non-whitespace (rule 2) and not
     * escaped (rule 4). Callers start at {@code contentStart + 1} for rule 3 and check rule 7 themselves.
     */
    private static int findEnd(String text, int from, String delimiter) {
        for (int k = text.indexOf(delimiter, from); k >= 0; k = text.indexOf(delimiter, k + 1)) {
            if (isEscaped(text, k)) {
                continue;
            }
            if (!isWhitespace(text.codePointBefore(k))
                    // docutils 0.23 accepts escaped whitespace ("\ ") before the end-string of interpreted text,
                    // but not before the other end-strings
                    || ("`".equals(delimiter) && isEscaped(text, k - 1))) {
                return k;
            }
        }
        return -1;
    }

    /** Rule 4: preceded by an odd number of backslashes. */
    private static boolean isEscaped(String text, int i) {
        int count = 0;
        for (int k = i - 1; k >= 0 && text.charAt(k) == '\\'; k--) {
            count++;
        }
        return count % 2 == 1;
    }

    private static boolean isWhitespace(int cp) {
        return Character.isWhitespace(cp) || Character.isSpaceChar(cp);
    }
}
