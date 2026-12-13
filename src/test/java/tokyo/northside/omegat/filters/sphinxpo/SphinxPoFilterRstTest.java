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
import org.omegat.filters2.po.PoFilter;
import org.omegat.util.TagUtil;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.Rule;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** reStructuredText handling of {@link SphinxPoFilter}, stage 1: markup protected as a whole. See also {@link SphinxPoFilterRstTagTest}. */
public class SphinxPoFilterRstTest extends TestFilterBase {

    private static final File SAMPLE =
            new File("src/test/resources/test/data/filters/sphinxpo/sphinx-sample/index-ja.po");

    @Rule
    public final LocaleRule localeRule = new LocaleRule(Locale.ENGLISH);

    /** Source text and protected parts of each entry, in order. */
    private static final class Entry {
        final String source;
        final List<ProtectedPart> parts;

        Entry(String source, List<ProtectedPart> parts) {
            this.source = source;
            this.parts = parts == null ? Collections.emptyList() : parts;
        }

        /** Texts of the protected parts, without the tags of markup with translatable content (stage 2). */
        List<String> texts() {
            return parts.stream()
                    .map(ProtectedPart::getTextInSourceSegment)
                    .filter(t -> !t.matches("</?[a-z][0-9]+>"))
                    .collect(Collectors.toList());
        }
    }

    private Map<String, Entry> parseSample(Map<String, String> options) throws Exception {
        Map<String, Entry> entries = new LinkedHashMap<>();
        new SphinxPoFilter().parseFile(SAMPLE, options, context, new IParseCallback() {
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
                entries.put(source, new Entry(source, protectedParts));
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
                entries.put(source, new Entry(source, protectedParts));
            }

            @Override
            public void linkPrevNextSegments() {}
        });
        return entries;
    }

    private static Entry startingWith(Map<String, Entry> entries, String prefix) {
        List<Entry> found = entries.values().stream()
                .filter(e -> e.source.startsWith(prefix))
                .collect(Collectors.toList());
        assertEquals(prefix, 1, found.size());
        return found.get(0);
    }

    // ------------------------------------------------------------------ protected parts

    @Test
    public void testProtectedPartsWithDefaultOptions() throws Exception {
        Map<String, Entry> e = parseSample(Collections.emptyMap());

        // translatable roles are not protected as a whole (their markup is handled in stage 2)
        assertEquals(Arrays.asList(":kbd:`Ctrl+S`"), startingWith(e, "Open the").texts());
        // literal and default role
        assertEquals(
                Arrays.asList("``layer.name()``", "`default role`"),
                startingWith(e, "The ``").texts());
        // non-translatable roles; those with an explicit title are handled in stage 2
        assertEquals(
                Arrays.asList(":ref:`getting_started`", ":doc:`index`"),
                startingWith(e, "See ").texts());
        // :file:, :envvar:, domain role and code role, longest first (equal lengths in source order)
        assertEquals(
                Arrays.asList(":py:func:`os.path.join`", ":file:`config.ini`", ":envvar:`APP_HOME`", ":class:`Layer`"),
                startingWith(e, "Use the").texts());
        // hyperlinks with text are handled in stage 2
        assertEquals(Collections.emptyList(), startingWith(e, "Visit").texts());
        // substitutions
        assertEquals(Arrays.asList("|logo|", "|app|"), startingWith(e, "|app|").texts());
        // footnotes and citations
        assertEquals(
                Arrays.asList("[CIT2002]_", "[#note]_", "[1]_"),
                startingWith(e, "This is a footnote").texts());
        // strong, emphasis and escaped markup are not protected
        assertEquals(Collections.emptyList(), startingWith(e, "<b0>Bold").texts());
        assertEquals(Collections.emptyList(), startingWith(e, "An escaped").texts());
        // the same literal twice is one protected part
        assertEquals(Arrays.asList("``x``"), startingWith(e, "Click").texts());
        assertEquals(Collections.emptyList(), startingWith(e, "Getting started").texts());
    }

    @Test
    public void testMergedWithPrintfPlaceholders() throws Exception {
        Map<String, Entry> e = parseSample(Collections.emptyMap());
        // rST parts come first, so the %s inside the literal is not a separate part
        assertEquals(
                Arrays.asList("``printf(\"%s\")``", "%s", "%d"),
                startingWith(e, "A placeholder").texts());
    }

    @Test
    public void testDetailsForTooltip() throws Exception {
        Map<String, Entry> e = parseSample(Collections.emptyMap());
        ProtectedPart kbd = startingWith(e, "Open the").parts.get(0);
        assertEquals(":kbd:`Ctrl+S`", kbd.getTextInSourceSegment());
        assertTrue(
                kbd.getDetailsFromSourceFile(), kbd.getDetailsFromSourceFile().contains(":kbd:"));
        ProtectedPart literal = startingWith(e, "The ``").parts.get(0);
        assertTrue(
                literal.getDetailsFromSourceFile(),
                literal.getDetailsFromSourceFile().contains("literal"));
        ProtectedPart subst = startingWith(e, "|app|").parts.get(1);
        assertTrue(
                subst.getDetailsFromSourceFile(),
                subst.getDetailsFromSourceFile().contains("|app|"));
    }

    // ------------------------------------------------------------------ options

    @Test
    public void testInlineMarkupNone() throws Exception {
        Map<String, Entry> e = parseSample(
                Collections.singletonMap(SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_NONE));
        assertEquals(Collections.emptyList(), startingWith(e, "Open the").texts());
        assertEquals(Collections.emptyList(), startingWith(e, "|app|").texts());
        // only the printf placeholders of the built-in filter
        assertEquals(
                Arrays.asList("%s", "%d", "%s"),
                startingWith(e, "A placeholder").texts());
    }

    @Test
    public void testDefaultRoleTranslate() throws Exception {
        Map<String, Entry> e = parseSample(Collections.singletonMap(
                SphinxPoFilter.OPTION_RST_DEFAULT_ROLE, SphinxPoFilter.RST_DEFAULT_ROLE_TRANSLATE));
        assertEquals(
                Arrays.asList("``layer.name()``"), startingWith(e, "The ``").texts());
    }

    @Test
    public void testNonTranslatableRolesOption() throws Exception {
        Map<String, Entry> e = parseSample(
                Collections.singletonMap(SphinxPoFilter.OPTION_RST_NON_TRANSLATABLE_ROLES, "guilabel, ref"));
        assertEquals(
                Arrays.asList(":guilabel:`Settings`"),
                startingWith(e, "Open the").texts());
        assertEquals(
                Arrays.asList(":ref:`getting_started`"), startingWith(e, "See ").texts());
        assertEquals(Collections.emptyList(), startingWith(e, "Use the").texts());
    }

    @Test
    public void testUnknownOptionValuesFallBackToDefaults() throws Exception {
        Map<String, String> options = new HashMap<>();
        options.put(SphinxPoFilter.OPTION_INLINE_MARKUP, "markdown");
        options.put(SphinxPoFilter.OPTION_RST_DEFAULT_ROLE, "whatever");
        Map<String, Entry> e = parseSample(options);
        assertEquals(
                Arrays.asList("``layer.name()``", "`default role`"),
                startingWith(e, "The ``").texts());
    }

    // ------------------------------------------------------------------ tag validation

    @Test
    public void testProtectedPartsAreValidatedAsTags() throws Exception {
        Map<String, Entry> e = parseSample(Collections.emptyMap());
        Entry entry = startingWith(e, "Use the");
        ProtectedPart[] parts = entry.parts.toArray(new ProtectedPart[0]);

        // OmegaT's tag validation compares the tags found by TagUtil.buildTagList in source and translation
        List<String> sourceTags = tagTexts(entry.source, parts);
        assertEquals(
                Arrays.asList(":file:`config.ini`", ":envvar:`APP_HOME`", ":py:func:`os.path.join`", ":class:`Layer`"),
                sourceTags);

        String good = ":file:`config.ini` ファイルと :envvar:`APP_HOME` 変数を使います。関数 :py:func:`os.path.join`"
                + " と :class:`Layer` は別の場所で説明します。";
        assertEquals(sourceTags, tagTexts(good, parts));

        // a translated role target is no longer the tag
        String broken = good.replace(":class:`Layer`", ":class:`レイヤー`");
        assertNotEquals(sourceTags, tagTexts(broken, parts));
    }

    private static List<String> tagTexts(String text, ProtectedPart[] parts) {
        return TagUtil.buildTagList(text, parts).stream().map(t -> t.tag).collect(Collectors.toList());
    }

    // ------------------------------------------------------------------ round trip

    @Test
    public void testRoundTrip() throws Exception {
        // translate every entry with its source text, as when all tags are kept
        Map<String, String> options = Collections.emptyMap();
        File out = new File(outFile.getPath() + ".po");
        new SphinxPoFilter().translateFile(SAMPLE, out, options, context, new IdentityTranslation());

        // the written msgstr equals the msgid for every entry
        Map<String, String> written = new LinkedHashMap<>();
        new SphinxPoFilter().parseFile(out, options, context, new IParseCallback() {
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
        List<String> mismatched = new ArrayList<>();
        for (Map.Entry<String, String> w : written.entrySet()) {
            if (!w.getKey().startsWith("Project-Id-Version") && !w.getKey().equals(w.getValue())) {
                mismatched.add(w.getKey() + " => " + w.getValue());
            }
        }
        assertTrue(written.size() > 10);
        assertEquals(Collections.emptyList(), mismatched);

        // and the file is byte for byte what the built-in filter writes
        File expected = new File(outFile.getPath() + "-builtin.po");
        new PoFilter().translateFile(SAMPLE, expected, options, context, new IdentityTranslation());
        assertArrayEquals(Files.readAllBytes(expected.toPath()), Files.readAllBytes(out.toPath()));
    }

    private static final class IdentityTranslation implements ITranslateCallback {
        @Override
        public void setPass(int pass) {}

        @Override
        public void linkPrevNextSegments() {}

        @Override
        public String getTranslation(String id, String source, String path) {
            return source;
        }

        @Override
        public String getTranslation(String id, String source) {
            return source;
        }
    }
}
