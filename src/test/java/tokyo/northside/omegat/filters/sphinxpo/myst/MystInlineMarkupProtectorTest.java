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
import java.util.List;

import org.junit.Test;
import tokyo.northside.omegat.filters.sphinxpo.markup.InlineMarkupProtector;
import tokyo.northside.omegat.filters.sphinxpo.markup.MarkupSpan;
import tokyo.northside.omegat.filters.sphinxpo.markup.RoleSet;

import static org.junit.Assert.assertEquals;

/**
 * Tests of {@link MystInlineMarkupProtector}.
 *
 * <p>"CM n.n" in the comments refers to a section of the CommonMark specification 0.31.2 (https://spec.commonmark.org/0.31.2/),
 * which markdown-it, the parser of myst-parser, follows. MyST syntax refers to
 * https://myst-parser.readthedocs.io/en/latest/syntax/roles-and-directives.html and the extension pages.
 * Many examples come from the LinkML documentation (https://linkml.io/linkml/, sources in docs/ of
 * https://github.com/linkml/linkml), the first target of the MyST support.
 */
public class MystInlineMarkupProtectorTest {

    private final InlineMarkupProtector protector = new MystInlineMarkupProtector();

    // ---------------------------------------------------------------- code spans (CM 6.1)

    @Test
    public void testCodeSpan() {
        assertSpans("Run `linkml config get` first", "P:LITERAL:`linkml config get`");
        assertSpans("``False``", "P:LITERAL:``False``");
        // a backtick string of another length inside
        assertSpans("`` a`b ``", "P:LITERAL:`` a`b ``");
        // CM 6.1: other markup inside a code span is not markup
        assertSpans("`*a* [b](c) <d@e.f>`", "P:LITERAL:`*a* [b](c) <d@e.f>`");
        // CM 6.1: no backslash escape inside; the backslash ends nothing
        assertSpans("`C:\\`", "P:LITERAL:`C:\\`");
        // unlike reStructuredText, code touching CJK text is recognized
        assertSpans("この`from`句", "P:LITERAL:`from`");
    }

    @Test
    public void testCodeSpanNotRecognized() {
        // CM 6.1: no closing backtick string of the same length
        assertSpans("`unterminated");
        assertSpans("``a`");
        assertSpans("`a``");
        // CM 2.4: an escaped backtick does not open
        assertSpans("\\`not code`");
    }

    // ---------------------------------------------------------------- roles

    @Test
    public void testNonTranslatableRole() {
        assertSpans(
                "the {class}`~linkml.utils.config.GlobalConfig` model",
                "P:ROLE(class):{class}`~linkml.utils.config.GlobalConfig`");
        assertSpans("{mod}`~linkml.utils.deprecation`", "P:ROLE(mod):{mod}`~linkml.utils.deprecation`");
        assertSpans("{ref}`label`", "P:ROLE(ref):{ref}`label`");
        assertSpans("{py:func}`f`", "P:ROLE(py:func):{py:func}`f`");
    }

    @Test
    public void testRoleWithExplicitTitle() {
        assertSpans(
                "{ref}`linkml-convert <data/conversion:linkml-convert>`",
                "T:ROLE(ref):{ref}`[linkml-convert] <data/conversion:linkml-convert>`");
        assertSpans(
                "See {ref}`FAQ: attributes vs slots <faq/modeling:when should i use attributes vs slots?>`",
                "T:ROLE(ref):{ref}`[FAQ: attributes vs slots] <faq/modeling:when should i use attributes vs slots?>`");
    }

    @Test
    public void testTranslatableRole() {
        assertSpans("{guilabel}`Save`", "T:ROLE(guilabel):{guilabel}`[Save]`");
        assertSpans(
                "{feature}`Coming Soon` **Labeled Arrays**",
                "T:ROLE(feature):{feature}`[Coming Soon]`",
                "T:STRONG:**[Labeled Arrays]**");
    }

    @Test
    public void testRoleConfiguration() {
        InlineMarkupProtector custom =
                new MystInlineMarkupProtector(new RoleSet(RoleSet.parseRoleList("guilabel")), false);
        assertSpans(
                custom,
                "{guilabel}`Save` {class}`X`",
                "P:ROLE(guilabel):{guilabel}`Save`",
                "T:ROLE(class):{class}`[X]`");
    }

    @Test
    public void testRoleNotRecognized() {
        // a role name is followed directly by a code span
        assertSpans("{ref} `label`", "P:LITERAL:`label`");
        // inside code, {key} is not a role
        assertSpans("a table `c_{key}`", "P:LITERAL:`c_{key}`");
        // an escaped brace
        assertSpans("\\{ref}`label`", "P:LITERAL:`label`");
        // no code span after the role
        assertSpans("{ref}`label");
    }

    // ---------------------------------------------------------------- links (CM 6.3)

    @Test
    public void testInlineLink() {
        assertSpans(
                "that you already have LinkML [installed](install)", "T:HYPERLINK_REFERENCE:[[installed]](install)");
        assertSpans(
                "see [Schema Profiles](#schema-profiles) below",
                "T:HYPERLINK_REFERENCE:[[Schema Profiles]](#schema-profiles)");
        assertSpans("[gen-csv](../generators/csv.rst)", "T:HYPERLINK_REFERENCE:[[gen-csv]](../generators/csv.rst)");
        // CM 6.3: destination in angle brackets, a title, balanced parentheses
        assertSpans("[a](<b c>)", "T:HYPERLINK_REFERENCE:[[a]](<b c>)");
        assertSpans("[a](https://x.org \"Title\")", "T:HYPERLINK_REFERENCE:[[a]](https://x.org \"Title\")");
        assertSpans("[a](f(x)) b", "T:HYPERLINK_REFERENCE:[[a]](f(x))");
        // empty link text: nothing to translate
        assertSpans("[](#x)", "P:HYPERLINK_REFERENCE:[](#x)");
    }

    @Test
    public void testLinkContainingCode() {
        // LinkML: code in the link text stays protected, the link text is translated
        assertSpans(
                "[`linkml config`](./config.md)",
                "T:HYPERLINK_REFERENCE:[[`linkml config`]](./config.md)",
                "P:LITERAL:`linkml config`");
        // CM 6.1: a code span takes precedence over the link
        assertSpans("[a `b](c)`", "P:LITERAL:`b](c)`");
    }

    @Test
    public void testLinkWithEmphasis() {
        assertSpans("[**bold** text](u)", "T:HYPERLINK_REFERENCE:[[**bold** text]](u)", "T:STRONG:**[bold]**");
        assertSpans("**[a](u)**", "T:STRONG:**[[a](u)]**", "T:HYPERLINK_REFERENCE:[[a]](u)");
    }

    @Test
    public void testLinkNotRecognized() {
        assertSpans("[a] (b)");
        assertSpans("[a](b c)");
        assertSpans("[a](b");
        assertSpans("a[0] = 1");
        // CM 6.3: no link inside a link; the inner one wins
        assertSpans("[a [b](c) d](e)", "T:HYPERLINK_REFERENCE:[[b]](c)");
    }

    @Test
    public void testReferenceLink() {
        assertSpans(
                "adapted from the [Contributor Covenant][homepage], version 1.4",
                "T:HYPERLINK_REFERENCE:[[Contributor Covenant]][homepage]");
        // collapsed and shortcut references cannot be told from text without the definitions
        assertSpans("[a][] and [b]");
    }

    @Test
    public void testImage() {
        assertSpans(
                "![rdf-visualization](https://example.org/a.png)",
                "T:IMAGE:![[rdf-visualization]](https://example.org/a.png)");
        assertSpans("![](a.png)", "P:IMAGE:![](a.png)");
        assertSpans("\\![a](b)", "T:HYPERLINK_REFERENCE:[[a]](b)");
    }

    @Test
    public void testFootnoteReference() {
        assertSpans("in the data directory[^platformdirs] (use", "P:FOOTNOTE_REFERENCE:[^platformdirs]");
        assertSpans("[^a b]");
    }

    // ---------------------------------------------------------------- autolinks and raw HTML (CM 6.5, 6.6)

    @Test
    public void testAutolink() {
        assertSpans(
                "For further reading, see <https://cthoyt.com/2026/01/06/bioregistry-linkml-validation.html>",
                "P:AUTOLINK:<https://cthoyt.com/2026/01/06/bioregistry-linkml-validation.html>");
        assertSpans("<mailto:a@b.c> <a@b.org>", "P:AUTOLINK:<mailto:a@b.c>", "P:AUTOLINK:<a@b.org>");
        // CM 6.5: no spaces
        assertSpans("<https://a b>");
        assertSpans("a <b c");
    }

    @Test
    public void testHtml() {
        assertSpans("<a href=\"#arrays\">Arrays</a>", "T:HTML(a):<a href=\"#arrays\">[Arrays]</a>");
        assertSpans("<a id=\"jsonldgen\"></a>", "P:HTML(a):<a id=\"jsonldgen\"></a>");
        // LinkML docs/schemas/uris-and-mappings.md: an element without text is protected as a whole
        assertSpans(
                "deck: <iframe src=\"https://docs.google.com/x/embed?start=false\" width=\"960\""
                        + " allowfullscreen=\"true\"></iframe>",
                "P:HTML(iframe):<iframe src=\"https://docs.google.com/x/embed?start=false\" width=\"960\""
                        + " allowfullscreen=\"true\"></iframe>");
        assertSpans("a <br> b<br/>", "P:HTML(br):<br>", "P:HTML(br):<br/>");
        assertSpans("x <!-- note --> y", "P:HTML:<!-- note -->");
        assertSpans("<b>bold <i>it</i></b>", "T:HTML(b):<b>[bold <i>it</i>]</b>", "T:HTML(i):<i>[it]</i>");
        // an unpaired tag is protected alone
        assertSpans("a <span> b", "P:HTML(span):<span>");
    }

    @Test
    public void testHtmlNotRecognized() {
        assertSpans("a < b > c");
        assertSpans("<ClassName");
        assertSpans("x <1> y");
    }

    // ---------------------------------------------------------------- emphasis (CM 6.2)

    @Test
    public void testEmphasis() {
        assertSpans("**Metamodel validation**", "T:STRONG:**[Metamodel validation]**");
        assertSpans("Parent directories are _not_ checked.", "T:EMPHASIS:_[not]_");
        assertSpans("an *and* b", "T:EMPHASIS:*[and]*");
        assertSpans("__s__", "T:STRONG:__[s]__");
        assertSpans("**`--validate`** now", "T:STRONG:**[`--validate`]**", "P:LITERAL:`--validate`");
        assertSpans("*a **b** c*", "T:EMPHASIS:*[a **b** c]*", "T:STRONG:**[b]**");
        // CM 6.2 rule of 3 and nesting: ***x*** is <em><strong>x</strong></em>
        assertSpans("***x***", "T:EMPHASIS:*[**x**]*", "T:STRONG:**[x]**");
    }

    @Test
    public void testEmphasisAroundCjk() {
        // left/right-flanking: CJK letters are neither whitespace nor punctuation
        assertSpans("これは**太字**です", "T:STRONG:**[太字]**");
        // TODO(stage 6): a closer after CJK punctuation and before a letter is not right-flanking, so CommonMark
        // does not see emphasis here; translations then lose their emphasis
        assertSpans("**「引用」**です");
    }

    @Test
    public void testEmphasisNotRecognized() {
        // CM 6.2: not left-flanking
        assertSpans("a * b *");
        // unlike reStructuredText, CommonMark sees emphasis inside a word with "*" (not with "_")
        assertSpans("2*3*4", "T:EMPHASIS:*[3]*");
        // intraword underscore
        assertSpans("snake_case_name");
        assertSpans("**unclosed");
        // escaped
        assertSpans("\\* note: If a replacement is not warranted");
        assertSpans("\\*a*");
    }

    // ---------------------------------------------------------------- attributes (attrs_inline)

    @Test
    public void testAttributes() {
        assertSpans("`a`{.cls}", "P:LITERAL:`a`", "P:ATTRIBUTES:{.cls}");
        assertSpans("[a](b){#id .c key=\"v\"}", "T:HYPERLINK_REFERENCE:[[a]](b)", "P:ATTRIBUTES:{#id .c key=\"v\"}");
        assertSpans("[text]{.underline}", "T:ATTRIBUTES:[[text]]{.underline}");
        // not attributes
        assertSpans("`a` {.cls}", "P:LITERAL:`a`");
        assertSpans("`a`{cls}", "P:LITERAL:`a`");
    }

    // ---------------------------------------------------------------- dollarmath

    @Test
    public void testMathOnlyWhenEnabled() {
        assertSpans("costs $5 and $10");
        InlineMarkupProtector math = new MystInlineMarkupProtector(new RoleSet(), true);
        assertSpans(math, "where $x^2$ is", "P:MATH:$x^2$");
        // myst-parser defaults dmath_allow_space and dmath_allow_digits to true: any text between two dollars
        assertSpans(math, "costs $5 and $10", "P:MATH:$5 and $");
        assertSpans(math, "\\$a$ and $$", "P:MATH:$ and $");
        assertSpans(math, "$$");
        assertSpans(math, "`$a$`", "P:LITERAL:`$a$`");
    }

    // ---------------------------------------------------------------- escapes and multi-line

    @Test
    public void testEscapes() {
        assertSpans("\\[a](b)");
        assertSpans("\\<https://a.b>");
        // a backslash before a non-punctuation character is a literal backslash
        assertSpans("\\a `b`", "P:LITERAL:`b`");
        assertSpans("\\\\`b`", "P:LITERAL:`b`");
    }

    @Test
    public void testMultiLine() {
        assertSpans("a `b\nc` [d\ne](f)", "P:LITERAL:`b\nc`", "T:HYPERLINK_REFERENCE:[[d\ne]](f)");
    }

    @Test
    public void testNoMarkup() {
        assertSpans("");
        assertSpans("Plain text, 100% (really).");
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
