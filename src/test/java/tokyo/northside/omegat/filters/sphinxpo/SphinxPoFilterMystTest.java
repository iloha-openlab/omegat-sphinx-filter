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

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * MyST handling of {@link SphinxPoFilter} and the choice of the markup per entry ({@code inlineMarkup=auto}).
 *
 * <p>The PO is written by the test. Its messages follow the LinkML documentation (https://linkml.io/linkml/), which
 * mixes reStructuredText and MyST (sources: docs/ of https://github.com/linkml/linkml); the references are in the
 * forms Sphinx writes for them.
 */
public class SphinxPoFilterMystTest extends TestFilterBase {

    private static final String MD_LINK = "Run [`linkml config`](./config.md) and see **the guide**.";
    private static final String MD_LINK_TAGGED = "Run <a0>`linkml config`</a0> and see <b1>the guide</b1>.";
    private static final String MD_ROLES = "See {ref}`Enums vs strings <faq/modeling:why would i want to use enums"
            + " over strings?>` and the {class}`~linkml.Foo` model.";
    private static final String MD_CODE = "Use `from` here.";
    private static final String RST = "Use ``linkml-convert`` with :guilabel:`Save`.";
    private static final String RST_TAGGED = "Use ``linkml-convert`` with <g0>Save</g0>.";
    private static final String MIXED = "Mixed ``x`` and `y`.";
    private static final String DOCSTRING = "Store in :class:`SQLStore` with ``memory``.";

    private static final String PO = "msgid \"\"\n"
            + "msgstr \"\"\n"
            + "\"Project-Id-Version: linkml \\n\"\n"
            + "\"Language: ja\\n\"\n"
            + "\"Plural-Forms: nplurals=1; plural=0;\\n\"\n"
            + "\"MIME-Version: 1.0\\n\"\n"
            + "\"Content-Type: text/plain; charset=utf-8\\n\"\n"
            + "\"Content-Transfer-Encoding: 8bit\\n\"\n"
            + "\n"
            + "#: ../../intro/install.md:3\n"
            + "msgid \"Run [`linkml config`](./config.md) and see **the guide**.\"\n"
            + "msgstr \"\"\n"
            + "\n"
            + "#: ../../schemas/models.md:10 ../../schemas/enums.md:4\n"
            + "msgid \"\"\n"
            + "\"See {ref}`Enums vs strings <faq/modeling:why would i want to use enums \"\n"
            + "\"over strings?>` and the {class}`~linkml.Foo` model.\"\n"
            + "msgstr \"\"\n"
            + "\n"
            + "#: ../../howtos/model-measurements.md:7\n"
            + "msgid \"Use `from` here.\"\n"
            + "msgstr \"ここで`from`を使います。\"\n"
            + "\n"
            + "#: ../../data/conversion.rst:5\n"
            + "msgid \"Use ``linkml-convert`` with :guilabel:`Save`.\"\n"
            + "msgstr \"\"\n"
            + "\n"
            + "#: ../../a.rst:1 ../../b.md:2\n"
            + "msgid \"Mixed ``x`` and `y`.\"\n"
            + "msgstr \"\"\n"
            + "\n"
            + "#: ../../packages/linkml/src/linkml/utils/sqlutils.py:docstring of linkml.utils.sqlutils.SQLStore:1\n"
            + "msgid \"Store in :class:`SQLStore` with ``memory``.\"\n"
            + "msgstr \"\"\n";

    @Rule
    public final LocaleRule localeRule = new LocaleRule(Locale.ENGLISH);

    private File po;

    private final List<LogRecord> logs = new ArrayList<>();
    private final Handler handler = new Handler() {
        @Override
        public void publish(LogRecord record) {
            logs.add(record);
        }

        @Override
        public void flush() {}

        @Override
        public void close() {}
    };

    @Before
    public void writePo() throws Exception {
        po = new File(outFile.getPath() + "-in.po");
        Files.write(po.toPath(), PO.getBytes(StandardCharsets.UTF_8));
        Logger logger = Logger.getLogger(SphinxPoFilter.class.getName());
        logger.addHandler(handler);
        logger.setLevel(Level.ALL);
    }

    @After
    public void removeHandler() {
        Logger logger = Logger.getLogger(SphinxPoFilter.class.getName());
        logger.removeHandler(handler);
        logger.setLevel(null);
    }

    // ------------------------------------------------------------------ choice of the markup

    @Test
    public void testAutoIsTheDefault() throws Exception {
        Map<String, Entry> e = parse(Collections.emptyMap());

        // .md: MyST, nested markup
        Entry link = e.get(MD_LINK_TAGGED);
        assertEquals(Collections.singletonList("`linkml config`"), link.wholeParts());
        assertEquals("MyST inline code", link.details("`linkml config`"));
        assertEquals("[", link.details("<a0>"));
        assertEquals("](./config.md)", link.details("</a0>"));
        assertEquals("**", link.details("<b1>"));

        Entry roles = e.get("See <r0>Enums vs strings</r0> and the {class}`~linkml.Foo` model.");
        assertEquals(Collections.singletonList("{class}`~linkml.Foo`"), roles.wholeParts());
        assertEquals("MyST role {class}", roles.details("{class}`~linkml.Foo`"));
        assertEquals("{ref}`", roles.details("<r0>"));
        assertEquals(" <faq/modeling:why would i want to use enums over strings?>`", roles.details("</r0>"));

        // .rst: reStructuredText
        Entry rst = e.get(RST_TAGGED);
        assertEquals(Collections.singletonList("``linkml-convert``"), rst.wholeParts());

        // generated by autodoc: reStructuredText
        assertEquals(
                java.util.Arrays.asList(":class:`SQLStore`", "``memory``"),
                e.get(DOCSTRING).wholeParts());

        // not determined: as the built-in filter
        assertTrue(e.get(MIXED).parts.isEmpty());

        // the number of those is logged once for the file
        List<String> messages = undeterminedMessages();
        assertEquals(messages.toString(), 1, messages.size());
        assertTrue(messages.get(0), messages.get(0).contains("1 entries"));
        assertTrue(messages.get(0), messages.get(0).contains(po.getName()));
    }

    @Test
    public void testUnknownValueIsAuto() throws Exception {
        Map<String, Entry> e = parse(options(SphinxPoFilter.OPTION_INLINE_MARKUP, "markdown"));
        assertTrue(e.containsKey(MD_LINK_TAGGED));
        assertTrue(e.containsKey(RST_TAGGED));
    }

    @Test
    public void testRstAsBefore() throws Exception {
        // an existing project with inlineMarkup=rst: every entry is reStructuredText, as up to stage 5
        Map<String, Entry> e = parse(options(SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_RST));
        Entry link = e.get("Run [`linkml config`](./config.md) and see <b0>the guide</b0>.");
        assertEquals(Collections.singletonList("`linkml config`"), link.wholeParts());
        assertEquals("reStructuredText interpreted text (default role)", link.details("`linkml config`"));
        assertTrue(e.containsKey(RST_TAGGED));
        assertEquals(java.util.Arrays.asList("``x``", "`y`"), e.get(MIXED).wholeParts());
        assertTrue(undeterminedMessages().isEmpty());
    }

    @Test
    public void testMystEverywhere() throws Exception {
        Map<String, Entry> e = parse(options(SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_MYST));
        assertTrue(e.containsKey(MD_LINK_TAGGED));
        // in MyST, ``linkml-convert`` and `Save` are code
        Entry rst = e.get(RST);
        assertEquals(java.util.Arrays.asList("``linkml-convert``", "`Save`"), rst.wholeParts());
        assertEquals(
                java.util.Arrays.asList("`SQLStore`", "``memory``"),
                e.get(DOCSTRING).wholeParts());
        assertTrue(undeterminedMessages().isEmpty());
    }

    @Test
    public void testNoneIsTheBuiltInFilter() throws Exception {
        Map<String, Entry> e = parse(options(SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_NONE));
        for (Entry entry : e.values()) {
            assertTrue(entry.source, entry.parts.isEmpty());
        }
        assertTrue(e.containsKey(MD_LINK));
        assertTrue(undeterminedMessages().isEmpty());
    }

    @Test
    public void testRoleOptionAppliesToMyst() throws Exception {
        Map<String, String> options = options(SphinxPoFilter.OPTION_RST_NON_TRANSLATABLE_ROLES, "ref");
        Entry roles = parse(options).get("See <r0>Enums vs strings</r0> and the <c1>~linkml.Foo</c1> model.");
        assertTrue(roles.wholeParts().isEmpty());
    }

    // ------------------------------------------------------------------ existing translations and writing

    @Test
    public void testExistingTranslation() throws Exception {
        Map<String, Entry> e = parse(Collections.emptyMap());
        assertEquals("ここで`from`を使います。", e.get(MD_CODE).translation);
    }

    @Test
    public void testExistingTranslationGetsTags() throws Exception {
        String translated = PO.replace(
                "msgid \"Run [`linkml config`](./config.md) and see **the guide**.\"\nmsgstr \"\"",
                "msgid \"Run [`linkml config`](./config.md) and see **the guide**.\"\n"
                        + "msgstr \"[`linkml config`](./config.md) を実行し、**ガイド** を見てください。\"");
        Files.write(po.toPath(), translated.getBytes(StandardCharsets.UTF_8));
        assertEquals(
                "<a0>`linkml config`</a0> を実行し、<b1>ガイド</b1> を見てください。",
                parse(Collections.emptyMap()).get(MD_LINK_TAGGED).translation);
    }

    @Test
    public void testRoundTripOfSources() throws Exception {
        // the source with its tags as translation gives the msgid back, with or without rstCjkBoundary
        for (String cjk : new String[] {SphinxPoFilter.RST_CJK_BOUNDARY_OFF, SphinxPoFilter.RST_CJK_BOUNDARY_FIX}) {
            Map<String, String> written =
                    translate(options(SphinxPoFilter.OPTION_RST_CJK_BOUNDARY, cjk), UnaryOperator.identity());
            written.remove(written.keySet().iterator().next()); // the header
            written.forEach((msgid, msgstr) -> assertEquals(msgid, msgid, msgstr));
            assertEquals(6, written.size());
        }
    }

    @Test
    public void testCjkBoundaryOnlyForRst() throws Exception {
        Map<String, String> translations = new HashMap<>();
        translations.put(RST_TAGGED, "``linkml-convert``を<g0>保存</g0>で使います。");
        translations.put(MD_CODE, "ここで`from`を使います。");
        translations.put(MD_LINK_TAGGED, "<a0>`linkml config`</a0>を実行し、<b1>ガイド</b1>を見てください。");
        translations.put(MIXED, "混在``x``と`y`。");
        Map<String, String> written =
                translate(options(SphinxPoFilter.OPTION_RST_CJK_BOUNDARY, "fix"), translations::get);
        assertEquals("``linkml-convert``\\ を\\ :guilabel:`保存`\\ で使います。", written.get(RST));
        // MyST: "\ " is not an escape in CommonMark and would show as a backslash
        assertEquals("ここで`from`を使います。", written.get(MD_CODE));
        assertEquals("[`linkml config`](./config.md)を実行し、**ガイド**を見てください。", written.get(MD_LINK));
        // not determined: left as it is
        assertEquals("混在``x``と`y`。", written.get(MIXED));
    }

    @Test
    public void testCjkBoundaryWarnOnlyForRst() throws Exception {
        Map<String, String> translations = new HashMap<>();
        translations.put(RST_TAGGED, "``linkml-convert``を<g0>保存</g0>で使います。");
        translations.put(MD_CODE, "ここで`from`を使います。");
        translate(options(SphinxPoFilter.OPTION_RST_CJK_BOUNDARY, "warn"), translations::get);
        List<String> warnings = new ArrayList<>();
        for (LogRecord r : logs) {
            if (r.getLevel() == Level.WARNING) {
                warnings.add(r.getMessage());
            }
        }
        assertEquals(warnings.toString(), 1, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).contains("Use ``linkml-convert``"));
    }

    // ------------------------------------------------------------------ tag validation

    @Test
    public void testTagValidationOfNestedMarkup() throws Exception {
        Entry entry = parse(Collections.emptyMap()).get(MD_LINK_TAGGED);
        assertTrue(validate(entry, "<a0>`linkml config`</a0> を実行し、<b1>ガイド</b1> を見てください。"));
        // the code inside the link is protected
        assertFalse(validate(entry, "<a0>linkml config</a0> を実行し、<b1>ガイド</b1> を見てください。"));
        // a missing closing tag
        assertFalse(validate(entry, "<a0>`linkml config` を実行し、<b1>ガイド</b1> を見てください。"));
        // crossing pairs
        assertFalse(validate(entry, "<a0>`linkml config` を実行し、<b1></a0>ガイド</b1> を見てください。"));
    }

    private static boolean validate(Entry entry, String translation) {
        SourceTextEntry ste = new SourceTextEntry(
                new EntryKey("in.po", entry.source, null, null, null, null),
                1,
                null,
                null,
                new ArrayList<>(entry.parts));
        TMXEntry tmx = new TMXEntryFactoryForTest()
                .setSource(entry.source)
                .setTranslation(translation)
                .build();
        ErrorReport report = new ErrorReport(ste, tmx);
        TagValidation.inspectOmegaTTags(ste, report);
        return report.isEmpty();
    }

    // ------------------------------------------------------------------ helpers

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

        /** The texts of the parts protected as a whole, not the tags. */
        List<String> wholeParts() {
            List<String> result = new ArrayList<>();
            for (ProtectedPart p : parts) {
                if (!p.getTextInSourceSegment().matches("</?[a-z][0-9]+>")) {
                    result.add(p.getTextInSourceSegment());
                }
            }
            return result;
        }

        String details(String text) {
            for (ProtectedPart p : parts) {
                if (p.getTextInSourceSegment().equals(text)) {
                    return p.getDetailsFromSourceFile();
                }
            }
            throw new AssertionError("no part " + text + " in " + source);
        }
    }

    private static Map<String, String> options(String key, String value) {
        Map<String, String> options = new HashMap<>();
        options.put(key, value);
        return options;
    }

    private List<String> undeterminedMessages() {
        List<String> messages = new ArrayList<>();
        for (LogRecord r : logs) {
            if (r.getMessage().contains("not protected")) {
                messages.add(r.getMessage());
            }
        }
        return messages;
    }

    /** Parses the PO, source with tags to entry. */
    private Map<String, Entry> parse(Map<String, String> options) throws Exception {
        return parse(po, options);
    }

    private Map<String, Entry> parse(File file, Map<String, String> options) throws Exception {
        Map<String, Entry> entries = new LinkedHashMap<>();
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
                entries.put(source, new Entry(source, translation, protectedParts));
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
                entries.put(source, new Entry(source, translation, protectedParts));
            }

            @Override
            public void linkPrevNextSegments() {}
        });
        return entries;
    }

    /** Translates the PO and reads back msgid to msgstr with inlineMarkup=none (no tags). */
    private Map<String, String> translate(Map<String, String> options, UnaryOperator<String> translator)
            throws Exception {
        File out = new File(outFile.getPath() + "-out.po");
        new SphinxPoFilter().translateFile(po, out, options, context, new ITranslateCallback() {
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
        });
        Map<String, String> written = new LinkedHashMap<>();
        for (Entry e : parse(out, options(SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_NONE))
                .values()) {
            written.put(e.source, e.translation);
        }
        return written;
    }
}
