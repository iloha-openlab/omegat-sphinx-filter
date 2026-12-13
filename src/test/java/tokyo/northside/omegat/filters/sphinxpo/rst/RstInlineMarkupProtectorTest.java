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
import java.util.Collections;
import java.util.List;

import org.junit.Test;
import tokyo.northside.omegat.filters.sphinxpo.markup.InlineMarkupProtector;
import tokyo.northside.omegat.filters.sphinxpo.markup.MarkupSpan;

import static org.junit.Assert.assertEquals;

/**
 * Tests of {@link RstInlineMarkupProtector}.
 *
 * <p>"Rule n" in the comments refers to the numbered list in "Inline markup recognition rules" of the
 * reStructuredText specification:
 * https://docutils.sourceforge.io/docs/ref/rst/restructuredtext.html#inline-markup-recognition-rules
 *
 * <ol>
 *   <li>start-strings must be immediately followed by non-whitespace;
 *   <li>end-strings must be immediately preceded by non-whitespace;
 *   <li>the end-string must be separated by at least one character from the start-string;
 *   <li>start- and end-strings must not be preceded by an unescaped backslash (except the end-string of inline
 *       literals);
 *   <li>a start-string preceded by an opening quote/bracket must not be followed by the matching closing one;
 *   <li>start-strings must start a text block or be preceded by whitespace, {@code - : / ' " < ( [ {} or a similar
 *       non-ASCII punctuation character (Pd, Po, Ps, Pi, Pf);
 *   <li>end-strings must end a text block or be followed by whitespace, {@code - . , : ; ! ? \ / ' " ) ] } >} or a
 *       similar non-ASCII punctuation character (Pd, Po, Pe, Pf, Pi).
 * </ol>
 *
 * <p>Spans are written as {@code P:KIND:whole} when the whole span is protected and as {@code
 * T:KIND:prefix[content]suffix} when the content is translatable and only the prefix and the suffix are protected.
 */
public class RstInlineMarkupProtectorTest {

    private final InlineMarkupProtector protector = new RstInlineMarkupProtector();

    private final InlineMarkupProtector translateDefaultRole = new RstInlineMarkupProtector(
            RstInlineMarkupProtector.DEFAULT_NON_TRANSLATABLE_ROLES, RstInlineMarkupProtector.DefaultRole.TRANSLATE);

    // ---------------------------------------------------------------- inline literals

    @Test
    public void testLiteral() {
        assertSpans("Use ``from`` here", "P:LITERAL:``from``");
        assertSpans("``from``", "P:LITERAL:``from``");
        assertSpans("``a b``, ``c``.", "P:LITERAL:``a b``", "P:LITERAL:``c``");
        // whitespace (including a line break from a multi-line msgid) inside is fine
        assertSpans("``a\nb``", "P:LITERAL:``a\nb``");
        // other markup characters inside a literal are not markup
        assertSpans("``*a* `b` |c|``", "P:LITERAL:``*a* `b` |c|``");
    }

    @Test
    public void testLiteralBackslash() {
        // rule 4: a backslash does not disable the end-string of an inline literal
        assertSpans("``C:\\``", "P:LITERAL:``C:\\``");
        // rule 4: an escaped start-string is not markup
        assertSpans("\\``from``");
    }

    @Test
    public void testLiteralNotRecognized() {
        // rule 1: start-string followed by whitespace
        assertSpans("`` from``");
        // rule 2: end-string preceded by whitespace, and no other end-string
        assertSpans("``from ``");
        // rule 3: empty content
        assertSpans("````");
        // rule 7: end-string followed by a letter
        assertSpans("``x``y");
        // no end-string at all
        assertSpans("``unterminated");
    }

    @Test
    public void testLiteralSurroundingPunctuation() {
        // rules 6 and 7: ASCII punctuation around
        assertSpans("(``x``)", "P:LITERAL:``x``");
        assertSpans("``x``.", "P:LITERAL:``x``");
        assertSpans("-``x``-", "P:LITERAL:``x``");
        // rules 6 and 7: non-ASCII punctuation around (Ps/Pe, Po)
        assertSpans("「``from``」", "P:LITERAL:``from``");
        assertSpans("（``from``）", "P:LITERAL:``from``");
        assertSpans("、``from``。", "P:LITERAL:``from``");
    }

    // ---------------------------------------------------------------- CJK boundaries

    @Test
    public void testCjkAdjacentNotRecognized() {
        // rule 6: start-string preceded by a CJK letter (category Lo)
        assertSpans("この``from``句は");
        // rule 7: end-string followed by a CJK letter
        assertSpans("この ``from``句は");
        assertSpans("保存は:guilabel:`Save`です");
        assertSpans("太字**bold**です");
    }

    @Test
    public void testCjkWithEscapedSpace() {
        // "\ " is an escaped whitespace: it disappears from the output but satisfies rules 6 and 7
        assertSpans("この\\ ``from``\\ 句は", "P:LITERAL:``from``");
        assertSpans("保存は\\ :guilabel:`Save`\\ です", "T:ROLE(guilabel)::guilabel:`[Save]`");
    }

    // ---------------------------------------------------------------- escaped whitespace before an end-string

    @Test
    public void testEscapedWhitespaceBeforeEndString() {
        // rule 2 as implemented by docutils 0.23: escaped whitespace before the end-string counts as
        // non-whitespace for interpreted text only
        assertSpans("p `a\\ ` q", "P:INTERPRETED:`a\\ `");
        assertSpans("p *a\\ * q");
        assertSpans("p **a\\ ** q");
        assertSpans("p |a\\ | q");
        assertSpans("p ``a\\ `` q");
    }

    // ---------------------------------------------------------------- interpreted text, default role

    @Test
    public void testDefaultRoleProtected() {
        assertSpans("`from`", "P:INTERPRETED:`from`");
        assertSpans("the `from` clause", "P:INTERPRETED:`from`");
    }

    @Test
    public void testDefaultRoleTranslated() {
        assertSpans(translateDefaultRole, "`from`", "T:INTERPRETED:`[from]`");
    }

    @Test
    public void testDefaultRoleNotRecognized() {
        // rule 6
        assertSpans("a`from`");
        // rule 7
        assertSpans("`from`a");
        // rule 1 and rule 2
        assertSpans("` from`");
        assertSpans("`from `");
        // rule 4: escaped start-string and escaped end-string
        assertSpans("\\`not interpreted\\`");
        assertSpans("`not interpreted\\`");
    }

    // ---------------------------------------------------------------- roles

    @Test
    public void testNonTranslatableRole() {
        assertSpans(":ref:`label`", "P:ROLE(ref)::ref:`label`");
        assertSpans("see :doc:`/path/to/doc`.", "P:ROLE(doc)::doc:`/path/to/doc`");
        assertSpans(":kbd:`Ctrl+C`", "P:ROLE(kbd)::kbd:`Ctrl+C`");
        assertSpans(":math:`a < b`", "P:ROLE(math)::math:`a < b`");
        // role names are case-insensitive in docutils
        assertSpans(":REF:`label`", "P:ROLE(ref)::REF:`label`");
    }

    @Test
    public void testNonTranslatableRoleWithExplicitTitle() {
        assertSpans(":ref:`Text <label>`", "T:ROLE(ref)::ref:`[Text] <label>`");
        assertSpans(":doc:`The guide </path/doc>`", "T:ROLE(doc)::doc:`[The guide] </path/doc>`");
        // Sphinx does not require whitespace before '<'
        assertSpans(":ref:`Text<label>`", "T:ROLE(ref)::ref:`[Text]<label>`");
        // empty title: nothing to translate
        assertSpans(":ref:`<label>`", "P:ROLE(ref)::ref:`<label>`");
        // :kbd: has no explicit-title syntax; the whole content is protected
        assertSpans(":kbd:`Ctrl <x>`", "P:ROLE(kbd)::kbd:`Ctrl <x>`");
    }

    @Test
    public void testTranslatableRole() {
        assertSpans(":guilabel:`Save`", "T:ROLE(guilabel)::guilabel:`[Save]`");
        assertSpans(":menuselection:`A --> B`", "T:ROLE(menuselection)::menuselection:`[A --> B]`");
        assertSpans(
                "Click :guilabel:`Save` or :menuselection:`File --> Exit`.",
                "T:ROLE(guilabel)::guilabel:`[Save]`",
                "T:ROLE(menuselection)::menuselection:`[File --> Exit]`");
    }

    @Test
    public void testRoleSuffix() {
        // a role can also follow the interpreted text
        assertSpans("`label`:ref:", "P:ROLE(ref):`label`:ref:");
        assertSpans("`Save`:guilabel:", "T:ROLE(guilabel):`[Save]`:guilabel:");
    }

    @Test
    public void testRoleNotRecognized() {
        // rule 6 at the role prefix: "foo:ref:" is plain text, but the backquote is preceded by ':' and
        // starts interpreted text with the default role (docutils does the same)
        assertSpans("foo:ref:`x`", "P:INTERPRETED:`x`");
        // rule 7
        assertSpans(":guilabel:`Save`s");
        // a role together with a reference suffix is an error in docutils: leave it alone
        assertSpans(":ref:`x`_");
    }

    @Test
    public void testDomainAndCodeRolesProtectedByDefault() {
        // every role with an explicit domain matches "*:*" in the default list
        assertSpans(":py:func:`os.path.join`", "P:ROLE(py:func)::py:func:`os.path.join`");
        assertSpans(":c:macro:`PY_SSIZE_T_CLEAN`", "P:ROLE(c:macro)::c:macro:`PY_SSIZE_T_CLEAN`");
        // domain roles are cross-reference roles: an explicit title is still translated
        assertSpans(":py:func:`join paths <os.path.join>`", "T:ROLE(py:func)::py:func:`[join paths] <os.path.join>`");
        // code and object roles of the default domain
        assertSpans(":func:`len`", "P:ROLE(func)::func:`len`");
        assertSpans(":class:`QgsVectorLayer`", "P:ROLE(class)::class:`QgsVectorLayer`");
        assertSpans(":samp:`print 1+{variable}`", "P:ROLE(samp)::samp:`print 1+{variable}`");
        assertSpans(":command:`qgis_process`", "P:ROLE(command)::command:`qgis_process`");
    }

    @Test
    public void testWildcardRoles() {
        InlineMarkupProtector pyOnly = new RstInlineMarkupProtector(
                RstInlineMarkupProtector.parseRoleList("py:*"), RstInlineMarkupProtector.DefaultRole.PROTECT);
        assertSpans(pyOnly, ":py:func:`len`", "P:ROLE(py:func)::py:func:`len`");
        assertSpans(pyOnly, ":c:func:`len`", "T:ROLE(c:func)::c:func:`[len]`");
        assertSpans(pyOnly, ":func:`len`", "T:ROLE(func)::func:`[len]`");
    }

    @Test
    public void testCustomRoleList() {
        InlineMarkupProtector custom = new RstInlineMarkupProtector(
                RstInlineMarkupProtector.parseRoleList("guilabel, py:func"),
                RstInlineMarkupProtector.DefaultRole.PROTECT);
        assertSpans(custom, ":guilabel:`Save`", "P:ROLE(guilabel)::guilabel:`Save`");
        assertSpans(custom, ":py:func:`os.path.join`", "P:ROLE(py:func)::py:func:`os.path.join`");
        // ref is no longer in the list, so its content is translatable as a whole
        assertSpans(custom, ":ref:`label`", "T:ROLE(ref)::ref:`[label]`");
    }

    @Test
    public void testParseRoleList() {
        assertEquals(
                new java.util.HashSet<>(Arrays.asList("ref", "doc", "py:func")),
                RstInlineMarkupProtector.parseRoleList(" ref,DOC,, py:func ,"));
        assertEquals(Collections.emptySet(), RstInlineMarkupProtector.parseRoleList(""));
        assertEquals(Collections.emptySet(), RstInlineMarkupProtector.parseRoleList(null));
    }

    // ---------------------------------------------------------------- hyperlink references

    @Test
    public void testHyperlinkWithEmbeddedUri() {
        assertSpans("`QGIS <https://qgis.org>`_", "T:HYPERLINK_REFERENCE:`[QGIS] <https://qgis.org>`_");
        assertSpans("`QGIS <https://qgis.org>`__", "T:HYPERLINK_REFERENCE:`[QGIS] <https://qgis.org>`__");
        assertSpans(
                "Visit `QGIS web site <https://qgis.org>`_.",
                "T:HYPERLINK_REFERENCE:`[QGIS web site] <https://qgis.org>`_");
        // embedded alias
        assertSpans("`QGIS <qgis_>`_", "T:HYPERLINK_REFERENCE:`[QGIS] <qgis_>`_");
        // only the URI: nothing to translate
        assertSpans("`<https://qgis.org>`_", "P:HYPERLINK_REFERENCE:`<https://qgis.org>`_");
    }

    @Test
    public void testAnonymousHyperlink() {
        assertSpans("`anon`__", "T:HYPERLINK_REFERENCE:`[anon]`__");
    }

    @Test
    public void testNamedHyperlink() {
        // the text of a named reference is the name of its target, so it is protected
        assertSpans("`named`_", "P:HYPERLINK_REFERENCE:`named`_");
        // docutils needs whitespace before '<' for an embedded URI; this is a reference named
        // "QGIS<https://qgis.org>"
        assertSpans("`QGIS<https://qgis.org>`_", "P:HYPERLINK_REFERENCE:`QGIS<https://qgis.org>`_");
    }

    @Test
    public void testHyperlinkNotRecognized() {
        // rule 7
        assertSpans("`QGIS <https://qgis.org>`_s");
        // rule 6
        assertSpans("x`QGIS <https://qgis.org>`_");
    }

    // ---------------------------------------------------------------- substitution references

    @Test
    public void testSubstitution() {
        assertSpans("|qgis|", "P:SUBSTITUTION_REFERENCE:|qgis|");
        assertSpans("the |qgis| logo", "P:SUBSTITUTION_REFERENCE:|qgis|");
        assertSpans("|qgis|_", "P:SUBSTITUTION_REFERENCE:|qgis|_");
        assertSpans("|qgis|__", "P:SUBSTITUTION_REFERENCE:|qgis|__");
        assertSpans("|new project|.", "P:SUBSTITUTION_REFERENCE:|new project|");
    }

    @Test
    public void testSubstitutionNotRecognized() {
        // rule 6
        assertSpans("a|qgis|");
        // rule 1 and rule 2
        assertSpans("| qgis|");
        assertSpans("|qgis |");
        // rule 7
        assertSpans("|qgis|x");
        // rule 4
        assertSpans("\\|qgis|");
        // a lone bar
        assertSpans("a | b");
    }

    @Test
    public void testDoubleBarIsNotAStartString() {
        // docutils start-string pattern for substitutions is \|(?!\|)
        assertSpans("p x||s| q");
        assertSpans("p ||s| q");
    }

    @Test
    public void testSubstitutionCjk() {
        assertSpans("ロゴ|qgis|です");
        assertSpans("ロゴ\\ |qgis|\\ です", "P:SUBSTITUTION_REFERENCE:|qgis|");
    }

    // ---------------------------------------------------------------- footnote and citation references

    @Test
    public void testFootnoteReference() {
        assertSpans("text [#]_", "P:FOOTNOTE_REFERENCE:[#]_");
        assertSpans("text [#note]_", "P:FOOTNOTE_REFERENCE:[#note]_");
        assertSpans("text [1]_.", "P:FOOTNOTE_REFERENCE:[1]_");
        assertSpans("text [*]_", "P:FOOTNOTE_REFERENCE:[*]_");
        assertSpans("[1]_ [2]_", "P:FOOTNOTE_REFERENCE:[1]_", "P:FOOTNOTE_REFERENCE:[2]_");
    }

    @Test
    public void testCitationReference() {
        assertSpans("see [CIT2002]_", "P:CITATION_REFERENCE:[CIT2002]_");
    }

    @Test
    public void testFootnoteNotRecognized() {
        // rule 6
        assertSpans("text[1]_");
        // rule 7
        assertSpans("[1]_x");
        // not a label
        assertSpans("[1 2]_");
        assertSpans("[1]");
        assertSpans("[]_");
        // rule 4
        assertSpans("\\[1]_");
    }

    // ---------------------------------------------------------------- strong and emphasis

    @Test
    public void testStrongAndEmphasis() {
        assertSpans("**bold**", "T:STRONG:**[bold]**");
        assertSpans("*em*", "T:EMPHASIS:*[em]*");
        assertSpans("**bold** and *em*.", "T:STRONG:**[bold]**", "T:EMPHASIS:*[em]*");
        assertSpans("(*em*)", "T:EMPHASIS:*[em]*");
        assertSpans("*two words*", "T:EMPHASIS:*[two words]*");
    }

    @Test
    public void testStrongAndEmphasisNotRecognized() {
        // rule 6: 2*3*4 is plain text
        assertSpans("2*3*4");
        // rule 1
        assertSpans("* item");
        assertSpans("a * b * c");
        // rule 7
        assertSpans("*a*b");
        // no end-string
        assertSpans("**not closed");
        assertSpans("*not closed");
        // rule 5: quoted
        assertSpans("a '*' b");
        assertSpans("a (*) b");
        assertSpans("「*」");
        // rule 4
        assertSpans("\\*not em*");
        assertSpans("*em\\*");
    }

    @Test
    public void testQuotedUsesDocutilsPairs() {
        // rule 5 applies to matching pairs only (docutils match_chars): 「 and ) are not a pair
        assertSpans("「*)x*", "T:EMPHASIS:*[)x]*");
        assertSpans("「*」x*");
        // quote pairs of different typographic conventions: ‚ (low-9) opens ‘ and ’
        assertSpans("‚*‘ *");
        assertSpans("‚*’ *");
    }

    @Test
    public void testDocutilsPunctuationExceptions() {
        // rule 6/7: docutils does not accept the section and pilcrow signs, though they are Po
        assertSpans("§*em*");
        assertSpans("*em*¶");
        // rule 6/7: nor ceiling/floor brackets
        assertSpans("⌈*em*⌉");
        // rule 7: docutils accepts the low-9 quotation marks after an end-string, though they are Ps
        assertSpans("*em*„", "T:EMPHASIS:*[em]*");
    }

    // ---------------------------------------------------------------- mixed

    @Test
    public void testMixed() {
        assertSpans(
                "Click :guilabel:`Save` (see :ref:`Saving <saving>`), type ``qgis`` and read |qgis| [#]_.",
                "T:ROLE(guilabel)::guilabel:`[Save]`",
                "T:ROLE(ref)::ref:`[Saving] <saving>`",
                "P:LITERAL:``qgis``",
                "P:SUBSTITUTION_REFERENCE:|qgis|",
                "P:FOOTNOTE_REFERENCE:[#]_");
    }

    @Test
    public void testStartRightAfterPreviousMarkup() {
        // docutils parses the rest of the text again after each construct, so a start-string right after the
        // previous end-string satisfies rule 6 although '`' or '*' before it would not
        assertSpans("``a``:ref:`b`", "P:LITERAL:``a``", "P:ROLE(ref)::ref:`b`");
        assertSpans("|s|:guilabel:`b`", "P:SUBSTITUTION_REFERENCE:|s|", "T:ROLE(guilabel)::guilabel:`[b]`");
        // rule 7 still applies to the previous end-string: "|s|" followed by '*' is not a substitution
        assertSpans("|s|*em*");
        // the same after a start-string without end-string: "**" is left as text, then `x` starts the rest
        assertSpans("**`x`", "P:INTERPRETED:`x`");
        // but not in the middle of plain text
        assertSpans("a*`x`");
    }

    @Test
    public void testInlineInternalTarget() {
        // an inline internal target is neither protected nor reported as markup; it is consumed so that
        // markup-like text inside it is not reported, as docutils does
        assertSpans("the _`target name` here");
        assertSpans("_`a :ref:`b` c`");
        assertSpans("_`t` and ``lit``", "P:LITERAL:``lit``");
        // rule 6: "x_`" is not a start-string, so the backquoted text is not a target
        assertSpans("x_`t`");
    }

    @Test
    public void testSimpleReference() {
        // simple references (word_, word__) are left as translatable text
        assertSpans("see Python_ and docs__.");
        // but they are consumed like in docutils: a role right after one starts at the boundary (rule 6)
        assertSpans("b__:ref:`x`", "P:ROLE(ref)::ref:`x`");
        // "b__x" is not a simple reference (rule 7), and ":ref:" is preceded by 'x' (rule 6); only the
        // backquote, preceded by ':', starts interpreted text with the default role
        assertSpans("b__x:ref:`x`", "P:INTERPRETED:`x`");
    }

    @Test
    public void testNoMarkup() {
        assertSpans("");
        assertSpans("Plain text without markup.");
        assertSpans("snake_case_name and a_b_");
    }

    @Test
    public void testSpanDetails() {
        String text = "see :ref:`Text <label>` now";
        List<MarkupSpan> spans = protector.find(text);
        assertEquals(1, spans.size());
        MarkupSpan span = spans.get(0);
        assertEquals(4, span.getStart());
        assertEquals(23, span.getEnd());
        assertEquals("ref", span.getRole());
        assertEquals("label", span.getTarget());
        assertEquals(":ref:`", span.prefix(text));
        assertEquals("Text", span.content(text));
        assertEquals(" <label>`", span.suffix(text));
        assertEquals(":ref:`Text <label>`", span.text(text));
    }

    // ---------------------------------------------------------------- helpers

    private void assertSpans(String text, String... expected) {
        assertSpans(protector, text, expected);
    }

    private static void assertSpans(InlineMarkupProtector p, String text, String... expected) {
        List<String> actual = new ArrayList<>();
        for (MarkupSpan s : p.find(text)) {
            actual.add(describe(text, s));
        }
        assertEquals(text, Arrays.asList(expected), actual);
    }

    static String describe(String text, MarkupSpan s) {
        String kind = s.getKind() + (s.getRole() == null ? "" : "(" + s.getRole() + ")");
        if (s.isTranslatableContent()) {
            return "T:" + kind + ":" + s.prefix(text) + "[" + s.content(text) + "]" + s.suffix(text);
        }
        return "P:" + kind + ":" + s.text(text);
    }
}
