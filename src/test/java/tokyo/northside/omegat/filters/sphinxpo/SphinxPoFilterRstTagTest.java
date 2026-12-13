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

import org.omegat.core.data.EntryKey;
import org.omegat.core.data.ProtectedPart;
import org.omegat.core.data.SourceTextEntry;
import org.omegat.core.data.TMXEntry;
import org.omegat.core.data.TMXEntryFactoryForTest;
import org.omegat.core.tagvalidation.ErrorReport;
import org.omegat.core.tagvalidation.TagValidation;
import org.omegat.filters.TestFilterBase;
import org.omegat.filters2.IFilter;
import org.omegat.filters2.IParseCallback;
import org.omegat.filters2.ITranslateCallback;
import org.omegat.filters2.po.PoFilter;
import org.omegat.util.Preferences;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import org.junit.Rule;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * reStructuredText handling of {@link SphinxPoFilter}, stage 2: markup with translatable content becomes paired
 * OmegaT tags.
 */
public class SphinxPoFilterRstTagTest extends TestFilterBase {

    private static final File DIR = new File("src/test/resources/test/data/filters/sphinxpo/sphinx-sample");
    private static final File SAMPLE = new File(DIR, "index-ja.po");
    private static final File TRANSLATED = new File(DIR, "index-ja-translated.po");

    private static final String OPEN = "Open the :guilabel:`Settings` dialog with :menuselection:`Edit --> Preferences`"
            + " and press :kbd:`Ctrl+S` to save.";
    private static final String OPEN_TAGGED =
            "Open the <g0>Settings</g0> dialog with <m1>Edit --> Preferences</m1> and press :kbd:`Ctrl+S` to save.";

    @Rule
    public final LocaleRule localeRule = new LocaleRule(Locale.ENGLISH);

    /** What the filter passes to OmegaT for one entry. */
    private static final class Entry {
        final String source;
        final String translation;
        final List<ProtectedPart> parts;

        Entry(String source, String translation, List<ProtectedPart> parts) {
            this.source = source;
            this.translation = translation;
            this.parts = parts == null ? Collections.emptyList() : parts;
        }

        Map<String, String> tags() {
            Map<String, String> tags = new LinkedHashMap<>();
            for (ProtectedPart p : parts) {
                if (p.getTextInSourceSegment().matches("</?[a-z][0-9]+>")) {
                    tags.put(p.getTextInSourceSegment(), p.getDetailsFromSourceFile());
                }
            }
            return tags;
        }
    }

    private List<Entry> parse(File file, Map<String, String> options) throws Exception {
        List<Entry> entries = new java.util.ArrayList<>();
        new SphinxPoFilter().parseFile(file, options, context, new IParseCallback() {
            @Override
            public void addEntry(
                    String id,
                    String source,
                    String translation,
                    boolean isFuzzy,
                    String comment,
                    String path,
                    IFilter filter,
                    List<ProtectedPart> protectedParts) {
                entries.add(new Entry(source, translation, protectedParts));
            }

            @Override
            public void addEntryWithProperties(
                    String id,
                    String source,
                    String translation,
                    boolean isFuzzy,
                    String[] props,
                    String path,
                    IFilter filter,
                    List<ProtectedPart> protectedParts) {
                entries.add(new Entry(source, translation, protectedParts));
            }

            @Override
            public void linkPrevNextSegments() {}
        });
        return entries;
    }

    private static Entry startingWith(List<Entry> entries, String prefix) {
        List<Entry> found =
                entries.stream().filter(e -> e.source.startsWith(prefix)).collect(Collectors.toList());
        assertEquals(prefix, 1, found.size());
        return found.get(0);
    }

    // ------------------------------------------------------------------ sources with tags

    @Test
    public void testTaggedSources() throws Exception {
        List<Entry> e = parse(SAMPLE, Collections.emptyMap());
        assertEquals(OPEN_TAGGED, startingWith(e, "Open the").source);
        assertEquals(
                "See :ref:`getting_started` and <r0>the first steps</r0> for details."
                        + " Read <d1>the manual</d1> or :doc:`index`.",
                startingWith(e, "See ").source);
        assertEquals(
                "Visit <a0>the project site</a0> or <a1>another page</a1> for more information.",
                startingWith(e, "Visit").source);
        assertEquals(
                "<b0>Bold text</b0> and <i1>emphasized text</i1> are translated, but 2*3*4 is plain text.",
                startingWith(e, "<b0>").source);
        assertEquals("Click <g0>OK</g0>. The value of ``x`` is ``x``.", startingWith(e, "Click").source);
        // nothing to tag
        assertEquals("|app| shows |logo| on the start screen.", startingWith(e, "|app|").source);
    }

    @Test
    public void testTagDetails() throws Exception {
        List<Entry> e = parse(SAMPLE, Collections.emptyMap());
        Map<String, String> open = new LinkedHashMap<>();
        open.put("<g0>", ":guilabel:`");
        open.put("</g0>", "`");
        open.put("<m1>", ":menuselection:`");
        open.put("</m1>", "`");
        assertEquals(open, startingWith(e, "Open the").tags());

        Map<String, String> see = new LinkedHashMap<>();
        see.put("<r0>", ":ref:`");
        see.put("</r0>", " <first_steps>`");
        see.put("<d1>", ":doc:`");
        see.put("</d1>", " </index>`");
        assertEquals(see, startingWith(e, "See ").tags());

        Map<String, String> visit = new LinkedHashMap<>();
        visit.put("<a0>", "`");
        visit.put("</a0>", " <https://example.org>`_");
        visit.put("<a1>", "`");
        visit.put("</a1>", " <https://example.org/other>`__");
        assertEquals(visit, startingWith(e, "Visit").tags());

        // the protected parts of stage 1 are still there
        assertTrue(startingWith(e, "Open the").parts.stream()
                .anyMatch(p -> p.getTextInSourceSegment().equals(":kbd:`Ctrl+S`")));
    }

    @Test
    public void testDefaultRoleTranslateIsTagged() throws Exception {
        List<Entry> e = parse(
                SAMPLE,
                Collections.singletonMap(
                        SphinxPoFilter.OPTION_RST_DEFAULT_ROLE, SphinxPoFilter.RST_DEFAULT_ROLE_TRANSLATE));
        assertEquals(
                "The ``layer.name()`` method returns the name, and <t0>default role</t0> text is interpreted.",
                startingWith(e, "The ``").source);
    }

    @Test
    public void testInlineMarkupNoneHasNoTags() throws Exception {
        List<Entry> e = parse(
                SAMPLE,
                Collections.singletonMap(SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_NONE));
        assertEquals(OPEN, startingWith(e, "Open the").source);
    }

    @Test
    public void testTagNamesAvoidTextOfTheSource() {
        RstMarkupAdapter adapter = RstMarkupAdapter.fromOptions(Collections.emptyMap());
        // "<g0>" is already in the source as text (in a literal), so the role gets another number
        RstMarkupAdapter.Segment s = adapter.segment("Type ``<g0>`` in :guilabel:`Find`.");
        assertEquals("Type ``<g0>`` in <g1>Find</g1>.", s.getText());
        assertEquals("Type ``<g0>`` in :guilabel:`Suchen`.", s.restore("Type ``<g0>`` in <g1>Suchen</g1>."));
    }

    // ------------------------------------------------------------------ existing translations

    @Test
    public void testExistingTranslationsGetTheTagsOfTheSource() throws Exception {
        List<Entry> e = parse(TRANSLATED, Collections.emptyMap());
        // reordered markup gets the tags of the matching source markup
        assertEquals(
                "<m1>編集 --> 設定</m1> で <g0>設定</g0> ダイアログを開き、:kbd:`Ctrl+S` で保存します。",
                startingWith(e, "Open the").translation);
        assertEquals("詳しくは <a0>プロジェクトのサイト</a0> または <a1>別のページ</a1> を見てください。", startingWith(e, "Visit").translation);
        assertEquals("<b0>太字</b0> と <i1>強調</i1> は訳しますが、2*3*4 はただのテキストです。", startingWith(e, "<b0>").translation);
        // markup the source does not have stays as text
        assertEquals("<g0>了解</g0> をクリックします。**注意**: ``x`` の値は ``x`` です。", startingWith(e, "Click").translation);
        assertNull(startingWith(e, "See ").translation);
    }

    @Test
    public void testTranslationMarkupWithOtherTargetStaysText() {
        RstMarkupAdapter adapter = RstMarkupAdapter.fromOptions(Collections.emptyMap());
        RstMarkupAdapter.Segment s = adapter.segment("See `the site <https://example.org>`_.");
        // the translator changed the URL: it is not the source's markup any more
        assertEquals("`サイト <https://example.org/ja>`_ を見てください。", s.toTags("`サイト <https://example.org/ja>`_ を見てください。"));
        assertEquals("<a0>サイト</a0> を見てください。", s.toTags("`サイト <https://example.org>`_ を見てください。"));
    }

    @Test
    public void testSameMarkupTwiceInSourceAndTranslation() {
        RstMarkupAdapter adapter = RstMarkupAdapter.fromOptions(Collections.emptyMap());
        RstMarkupAdapter.Segment s = adapter.segment("Press :guilabel:`OK` or :guilabel:`Cancel`.");
        assertEquals("Press <g0>OK</g0> or <g1>Cancel</g1>.", s.getText());
        // identical markup is assigned in order of appearance
        assertEquals("<g0>取消</g0> か <g1>了解</g1> を押します。", s.toTags(":guilabel:`取消` か :guilabel:`了解` を押します。"));
        // and a third one has no tag left
        assertEquals("<g0>a</g0> <g1>b</g1> :guilabel:`c`", s.toTags(":guilabel:`a` :guilabel:`b` :guilabel:`c`"));
    }

    // ------------------------------------------------------------------ restoring

    @Test
    public void testReorderedTagsAreRestored() throws Exception {
        Map<String, String> translations = new HashMap<>();
        translations.put(OPEN_TAGGED, "<m1>編集 --> 設定</m1> で <g0>設定</g0> ダイアログを開き、:kbd:`Ctrl+S` で保存します。");
        translations.put(
                "<b0>Bold text</b0> and <i1>emphasized text</i1> are translated, but 2*3*4 is plain text.",
                "<i1>強調</i1> と <b0>太字</b0> は訳しますが、2*3*4 はただのテキストです。");
        Map<String, String> written = translateAndRead(SAMPLE, translations::get);
        assertEquals(":menuselection:`編集 --> 設定` で :guilabel:`設定` ダイアログを開き、:kbd:`Ctrl+S` で保存します。", written.get(OPEN));
        assertEquals(
                "*強調* と **太字** は訳しますが、2*3*4 はただのテキストです。",
                written.get("**Bold text** and *emphasized text* are translated, but 2*3*4 is plain text."));
    }

    @Test
    public void testUnknownTagLikeTextIsKept() {
        RstMarkupAdapter adapter = RstMarkupAdapter.fromOptions(Collections.emptyMap());
        RstMarkupAdapter.Segment s = adapter.segment("Click :guilabel:`OK`.");
        assertEquals(":guilabel:`了解` <x9> をクリック", s.restore("<g0>了解</g0> <x9> をクリック"));
    }

    @Test
    public void testRoundTripOfExistingTranslations() throws Exception {
        // OmegaT gives back what the filter extracted, with tags ...
        Map<String, String> tagged = new HashMap<>();
        for (Entry entry : parse(TRANSLATED, Collections.emptyMap())) {
            tagged.put(entry.source, entry.translation);
        }
        File out = new File(outFile.getPath() + "-translated.po");
        new SphinxPoFilter().translateFile(TRANSLATED, out, Collections.emptyMap(), context, callback(tagged::get));

        // ... and the file is what the built-in filter writes with the translations as they are in the file
        Map<String, String> plain = new HashMap<>();
        for (Entry entry : parse(
                TRANSLATED,
                Collections.singletonMap(SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_NONE))) {
            plain.put(entry.source, entry.translation);
        }
        File expected = new File(outFile.getPath() + "-builtin.po");
        new PoFilter().translateFile(TRANSLATED, expected, Collections.emptyMap(), context, callback(plain::get));

        assertArrayEquals(Files.readAllBytes(expected.toPath()), Files.readAllBytes(out.toPath()));
        // the messages are unchanged (the built-in filter only rewrites the header on one line)
        List<String> in = Files.readAllLines(TRANSLATED.toPath());
        List<String> written = Files.readAllLines(out.toPath());
        assertEquals(in.subList(9, in.size()), written.subList(8, written.size()));
    }

    @Test
    public void testRoundTripOfSources() throws Exception {
        // the source with its tags as translation gives the msgid back, for every entry
        Map<String, String> written = translateAndRead(SAMPLE, UnaryOperator.identity());
        written.forEach((msgid, msgstr) -> {
            if (!msgid.startsWith("Project-Id-Version")) {
                assertEquals(msgid, msgid, msgstr);
            }
        });
        assertTrue(written.size() > 10);
    }

    // ------------------------------------------------------------------ tag validation

    @Test
    public void testTagValidation() throws Exception {
        Entry entry = startingWith(parse(SAMPLE, Collections.emptyMap()), "Open the");

        assertTrue(validate(entry, "<g0>設定</g0> ダイアログを <m1>編集 --> 設定</m1> で開き、:kbd:`Ctrl+S` で保存します。"));
        // a missing closing tag
        assertFalse(validate(entry, "<g0>設定 ダイアログを <m1>編集 --> 設定</m1> で開き、:kbd:`Ctrl+S` で保存します。"));
        // crossing pairs
        assertFalse(validate(entry, "<g0>設定 <m1>編集</g0> --> 設定</m1> で開き、:kbd:`Ctrl+S` で保存します。"));
        // closing tag before the opening tag
        assertFalse(validate(entry, "</g0>設定<g0> ダイアログを <m1>編集 --> 設定</m1>、:kbd:`Ctrl+S`。"));
        // a missing protected part of stage 1
        assertFalse(validate(entry, "<g0>設定</g0> ダイアログを <m1>編集 --> 設定</m1> で開き、保存します。"));
    }

    @Test
    public void testTagValidationOfReorderedPairs() throws Exception {
        Entry entry = startingWith(parse(SAMPLE, Collections.emptyMap()), "Open the");
        String reordered = "<m1>編集 --> 設定</m1> で <g0>設定</g0> ダイアログを開き、:kbd:`Ctrl+S` で保存します。";
        Preferences.setPreference(Preferences.LOOSE_TAG_ORDERING, true);
        try {
            assertTrue(validate(entry, reordered));
        } finally {
            Preferences.setPreference(Preferences.LOOSE_TAG_ORDERING, false);
        }
        // with strict ordering, OmegaT reports the order (as for any other filter)
        assertFalse(validate(entry, reordered));
    }

    private static boolean validate(Entry entry, String translation) {
        SourceTextEntry ste = new SourceTextEntry(
                new EntryKey("index-ja.po", entry.source, null, null, null, null),
                1,
                null,
                null,
                new java.util.ArrayList<>(entry.parts));
        TMXEntry tmx = new TMXEntryFactoryForTest()
                .setSource(entry.source)
                .setTranslation(translation)
                .build();
        ErrorReport report = new ErrorReport(ste, tmx);
        TagValidation.inspectOmegaTTags(ste, report);
        return report.isEmpty();
    }

    // ------------------------------------------------------------------ helpers

    private static ITranslateCallback callback(UnaryOperator<String> translator) {
        return new ITranslateCallback() {
            @Override
            public void setPass(int pass) {}

            @Override
            public void linkPrevNextSegments() {}

            @Override
            public String getTranslation(String id, String source, String path) {
                return translator.apply(source);
            }

            @Override
            public String getTranslation(String id, String source) {
                return translator.apply(source);
            }
        };
    }

    /** Translates a file and reads back msgid to msgstr with inlineMarkup=none (no tags). */
    private Map<String, String> translateAndRead(File file, UnaryOperator<String> translator) throws Exception {
        File out = new File(outFile.getPath() + ".po");
        new SphinxPoFilter().translateFile(file, out, Collections.emptyMap(), context, callback(translator));
        Map<String, String> written = new LinkedHashMap<>();
        for (Entry e : parse(
                out,
                Collections.singletonMap(SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_NONE))) {
            written.put(e.source, e.translation);
        }
        return written;
    }
}
