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
import org.omegat.filters.TestFilterBase;
import org.omegat.filters2.IFilter;
import org.omegat.filters2.IParseCallback;
import org.omegat.filters2.ITranslateCallback;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Option {@code rstCjkBoundary} of {@link SphinxPoFilter}: escaped whitespace where markup touches CJK text. */
public class SphinxPoFilterCjkBoundaryTest extends TestFilterBase {

    private static final File SAMPLE =
            new File("src/test/resources/test/data/filters/sphinxpo/sphinx-sample/index-ja.po");

    private static final String OPEN = "Open the :guilabel:`Settings` dialog with :menuselection:`Edit --> Preferences`"
            + " and press :kbd:`Ctrl+S` to save.";
    private static final String OPEN_TAGGED =
            "Open the <g0>Settings</g0> dialog with <m1>Edit --> Preferences</m1> and press :kbd:`Ctrl+S` to save.";
    private static final String LITERAL =
            "The ``layer.name()`` method returns the name, and `default role` text is" + " interpreted.";

    /** Translations as OmegaT gives them: with tags, without spaces around the markup. */
    private static final Map<String, String> TRANSLATIONS = new HashMap<>();

    static {
        TRANSLATIONS.put(OPEN_TAGGED, "<m1>編集 --> 設定</m1>で<g0>設定</g0>ダイアログを開き、:kbd:`Ctrl+S`で保存します。");
        TRANSLATIONS.put(LITERAL, "``layer.name()``メソッドは名前を返し、`default role`のテキストは解釈されます。");
        TRANSLATIONS.put(
                "<b0>Bold text</b0> and <i1>emphasized text</i1> are translated, but 2*3*4 is plain text.",
                "<b0>太字</b0> と <i1>強調</i1> は訳しますが、2*3*4 はただのテキストです。");
    }

    @Rule
    public final LocaleRule localeRule = new LocaleRule(Locale.ENGLISH);

    private final List<LogRecord> warnings = new ArrayList<>();
    private final Handler handler = new Handler() {
        @Override
        public void publish(LogRecord record) {
            if (record.getLevel().intValue() >= Level.WARNING.intValue()) {
                warnings.add(record);
            }
        }

        @Override
        public void flush() {}

        @Override
        public void close() {}
    };

    @Before
    public void addHandler() {
        Logger.getLogger(SphinxPoFilter.class.getName()).addHandler(handler);
    }

    @After
    public void removeHandler() {
        Logger.getLogger(SphinxPoFilter.class.getName()).removeHandler(handler);
    }

    @Test
    public void testOffIsTheDefault() throws Exception {
        Map<String, String> written = translate(Collections.emptyMap());
        assertEquals(":menuselection:`編集 --> 設定`で:guilabel:`設定`ダイアログを開き、:kbd:`Ctrl+S`で保存します。", written.get(OPEN));
        assertTrue(warnings.isEmpty());
    }

    @Test
    public void testFix() throws Exception {
        Map<String, String> written = translate(options("fix"));
        // the tags and the protected parts are where the markup is
        assertEquals(
                ":menuselection:`編集 --> 設定`\\ で\\ :guilabel:`設定`\\ ダイアログを開き、:kbd:`Ctrl+S`\\ で保存します。",
                written.get(OPEN));
        assertEquals("``layer.name()``\\ メソッドは名前を返し、`default role`\\ のテキストは解釈されます。", written.get(LITERAL));
        // spaces already there: nothing to do
        assertEquals(
                "**太字** と *強調* は訳しますが、2*3*4 はただのテキストです。",
                written.get("**Bold text** and *emphasized text* are translated, but 2*3*4 is plain text."));
        assertTrue(warnings.isEmpty());
    }

    @Test
    public void testFixIsIdempotent() throws Exception {
        // a translation fixed already (by the translator, or by an earlier fix) is written as it is
        Map<String, String> fixed = new HashMap<>(TRANSLATIONS);
        fixed.put(OPEN_TAGGED, "<m1>編集 --> 設定</m1>\\ で\\ <g0>設定</g0>\\ ダイアログを開き、:kbd:`Ctrl+S`\\ で保存します。");
        Map<String, String> written = translate(options("fix"), fixed);
        assertEquals(
                ":menuselection:`編集 --> 設定`\\ で\\ :guilabel:`設定`\\ ダイアログを開き、:kbd:`Ctrl+S`\\ で保存します。",
                written.get(OPEN));
    }

    @Test
    public void testWarn() throws Exception {
        Map<String, String> written = translate(options("warn"));
        // nothing changed ...
        assertEquals(":menuselection:`編集 --> 設定`で:guilabel:`設定`ダイアログを開き、:kbd:`Ctrl+S`で保存します。", written.get(OPEN));
        // ... but one warning for each segment, naming the file and the msgid
        assertEquals(2, warnings.size());
        String message = warnings.get(0).getMessage();
        assertTrue(message, message.contains("index-ja.po"));
        assertTrue(message, message.contains("Open the :guilabel:`Settings`"));
        assertTrue(warnings.get(1).getMessage().contains("The ``layer.name()``"));
    }

    @Test
    public void testUnknownValueIsOff() throws Exception {
        Map<String, String> written = translate(options("yes"));
        assertEquals(":menuselection:`編集 --> 設定`で:guilabel:`設定`ダイアログを開き、:kbd:`Ctrl+S`で保存します。", written.get(OPEN));
        assertTrue(warnings.isEmpty());
    }

    @Test
    public void testInlineMarkupNoneIgnoresTheOption() throws Exception {
        // without markup handling the filter is the built-in one: the option has no effect
        Map<String, String> options = options("fix");
        options.put(SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_NONE);
        Map<String, String> plain = new HashMap<>();
        plain.put(OPEN, "編集``x``設定");
        File out = new File(outFile.getPath() + "-none.po");
        File expected = new File(outFile.getPath() + "-builtin.po");
        new SphinxPoFilter().translateFile(SAMPLE, out, options, context, callback(plain));
        new org.omegat.filters2.po.PoFilter()
                .translateFile(SAMPLE, expected, Collections.emptyMap(), context, callback(plain));
        assertArrayEquals(Files.readAllBytes(expected.toPath()), Files.readAllBytes(out.toPath()));
    }

    @Test
    public void testSourcesAreNotChanged() throws Exception {
        // without translation the msgid is written: it is the author's text, not ours to change
        Map<String, String> written = translate(options("fix"), Collections.emptyMap());
        written.forEach((msgid, msgstr) -> assertTrue(msgid, msgstr == null || msgstr.isEmpty()));
        assertTrue(warnings.isEmpty());
    }

    // ------------------------------------------------------------------ helpers

    private static Map<String, String> options(String value) {
        Map<String, String> options = new HashMap<>();
        options.put(SphinxPoFilter.OPTION_RST_CJK_BOUNDARY, value);
        return options;
    }

    private Map<String, String> translate(Map<String, String> options) throws Exception {
        return translate(options, TRANSLATIONS);
    }

    /** Translates the sample and reads back msgid to msgstr with inlineMarkup=none (no tags). */
    private Map<String, String> translate(Map<String, String> options, Map<String, String> translations)
            throws Exception {
        File out = new File(outFile.getPath() + ".po");
        new SphinxPoFilter().translateFile(SAMPLE, out, options, context, callback(translations));
        Map<String, String> written = new LinkedHashMap<>();
        new SphinxPoFilter()
                .parseFile(
                        out,
                        Collections.singletonMap(
                                SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_NONE),
                        context,
                        new IParseCallback() {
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
                                written.put(source, translation);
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
                                written.put(source, translation);
                            }

                            @Override
                            public void linkPrevNextSegments() {}
                        });
        return written;
    }

    /** OmegaT's translation, or null as for an untranslated segment. */
    private static ITranslateCallback callback(Map<String, String> translations) {
        return new ITranslateCallback() {
            @Override
            public void setPass(int pass) {}

            @Override
            public void linkPrevNextSegments() {}

            @Override
            public String getTranslation(String id, String source, String path) {
                return translations.get(source);
            }

            @Override
            public String getTranslation(String id, String source) {
                return translations.get(source);
            }
        };
    }
}
