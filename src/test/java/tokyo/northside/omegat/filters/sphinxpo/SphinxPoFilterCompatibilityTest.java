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
import org.omegat.filters2.AbstractFilter;
import org.omegat.filters2.FilterContext;
import org.omegat.filters2.IFilter;
import org.omegat.filters2.IParseCallback;
import org.omegat.filters2.ITranslateCallback;
import org.omegat.filters2.po.PoFilter;
import org.omegat.tokenizer.DefaultTokenizer;
import org.omegat.util.Language;
import org.omegat.util.OStrings;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Runs OmegaT's built-in {@link PoFilter} and {@link SphinxPoFilter} side by side on every PO file of the test data,
 * with several option sets, UI locales and target languages, and checks that both extract the same entries with
 * {@code inlineMarkup=none}, and write the same bytes with or without inline markup handling.
 */
public class SphinxPoFilterCompatibilityTest extends TestFilterBase {

    private static final File DATA_DIR = new File("src/test/resources/test/data/filters/sphinxpo");

    private static final List<Locale> UI_LOCALES = Arrays.asList(Locale.ENGLISH, Locale.JAPANESE);

    private static final List<String> TARGET_LANGUAGES = Arrays.asList("be", "ja", "fr");

    private static Map<String, Map<String, String>> optionSets() {
        Map<String, Map<String, String>> sets = new LinkedHashMap<>();
        sets.put("default", Collections.emptyMap());
        sets.put("allowBlank=false", Collections.singletonMap(PoFilter.OPTION_ALLOW_BLANK, "false"));
        sets.put("allowBlank=true", Collections.singletonMap(PoFilter.OPTION_ALLOW_BLANK, "true"));
        sets.put("skipHeader", Collections.singletonMap(PoFilter.OPTION_SKIP_HEADER, "true"));
        sets.put(
                "allowEditingBlankSegment",
                Collections.singletonMap(PoFilter.OPTION_ALLOW_EDITING_BLANK_SEGMENT, "true"));
        sets.put(
                "autoFillInPluralStatement",
                Collections.singletonMap(PoFilter.OPTION_AUTO_FILL_IN_PLURAL_STATEMENT, "true"));
        sets.put("monolingual", Collections.singletonMap(PoFilter.OPTION_FORMAT_MONOLINGUAL, "true"));
        Map<String, String> all = new LinkedHashMap<>();
        all.put(PoFilter.OPTION_ALLOW_BLANK, "false");
        all.put(PoFilter.OPTION_SKIP_HEADER, "true");
        all.put(PoFilter.OPTION_ALLOW_EDITING_BLANK_SEGMENT, "true");
        all.put(PoFilter.OPTION_AUTO_FILL_IN_PLURAL_STATEMENT, "true");
        sets.put("all", all);
        return sets;
    }

    private static Map<String, UnaryOperator<String>> translators() {
        Map<String, UnaryOperator<String>> translators = new LinkedHashMap<>();
        translators.put("none", s -> null);
        translators.put("identity", s -> s);
        translators.put("edited", s -> "T[" + s + "]\twith tab\nand newline \"quoted\" \\ backslash");
        return translators;
    }

    @Test
    public void testSameBehaviourAsBuiltInPoFilter() throws Exception {
        File[] found = DATA_DIR.listFiles((dir, name) -> name.endsWith(".po"));
        assertTrue(found != null && found.length > 0);
        Arrays.sort(found);
        List<File> files = new ArrayList<>(Arrays.asList(found));
        files.add(new File(DATA_DIR, "sphinx-sample/index-ja.po"));
        files.add(new File(DATA_DIR, "sphinx-sample/index.pot"));

        Locale originalLocale = Locale.getDefault();
        int compared = 0;
        try {
            for (Locale locale : UI_LOCALES) {
                Locale.setDefault(locale);
                OStrings.loadBundle(locale);
                for (String target : TARGET_LANGUAGES) {
                    FilterContext ctx = new FilterContext(new Language("en"), new Language(target), false)
                            .setTargetTokenizerClass(DefaultTokenizer.class);
                    for (File file : files) {
                        for (Map.Entry<String, Map<String, String>> options :
                                optionSets().entrySet()) {
                            String label = locale + "/" + target + "/" + file.getName() + "/" + options.getKey();
                            // inlineMarkup=none: the same entries, protected parts included
                            Map<String, String> none = withInlineMarkup(options.getValue(), "none");
                            assertEquals(
                                    label + " parse",
                                    parse(new PoFilter(), file, options.getValue(), ctx),
                                    parse(new SphinxPoFilter(), file, none, ctx));
                            for (Map.Entry<String, UnaryOperator<String>> tr :
                                    translators().entrySet()) {
                                Result expected =
                                        translate(new PoFilter(), file, options.getValue(), ctx, tr.getValue());
                                // the written file does not depend on inlineMarkup in stage 1
                                for (String markup : Arrays.asList("none", "rst")) {
                                    String l = label + "/" + tr.getKey() + "/" + markup;
                                    Result actual = translate(
                                            new SphinxPoFilter(),
                                            file,
                                            withInlineMarkup(options.getValue(), markup),
                                            ctx,
                                            tr.getValue());
                                    assertEquals(l + " exception", expected.error, actual.error);
                                    assertArrayEquals(l + " output", expected.bytes, actual.bytes);
                                    compared++;
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            Locale.setDefault(originalLocale);
            OStrings.loadBundle(originalLocale);
        }
        assertTrue(compared > 0);
    }

    private static Map<String, String> withInlineMarkup(Map<String, String> options, String value) {
        Map<String, String> result = new LinkedHashMap<>(options);
        result.put(SphinxPoFilter.OPTION_INLINE_MARKUP, value);
        return result;
    }

    private static List<String> parse(
            AbstractFilter filter, File file, Map<String, String> options, FilterContext ctx) {
        List<String> entries = new ArrayList<>();
        try {
            filter.parseFile(file, options, ctx, new IParseCallback() {
                @Override
                public void addEntry(
                        String id,
                        String source,
                        String translation,
                        boolean isFuzzy,
                        String comment,
                        String path,
                        IFilter f,
                        List<ProtectedPart> protectedParts) {
                    entries.add("addEntry id=" + id + " src=" + source + " tr=" + translation + " fuzzy=" + isFuzzy
                            + " comment=" + comment + " path=" + path + " pp=" + describe(protectedParts));
                }

                @Override
                public void addEntryWithProperties(
                        String id,
                        String source,
                        String translation,
                        boolean isFuzzy,
                        String[] props,
                        String path,
                        IFilter f,
                        List<ProtectedPart> protectedParts) {
                    entries.add("addEntryWithProperties id=" + id + " src=" + source + " tr=" + translation
                            + " fuzzy=" + isFuzzy + " props=" + Arrays.toString(props) + " path=" + path + " pp="
                            + describe(protectedParts));
                }

                @Override
                public void linkPrevNextSegments() {
                    entries.add("linkPrevNextSegments");
                }
            });
        } catch (Exception e) {
            entries.add("exception " + e.getClass().getName() + ": " + e.getMessage());
        }
        return entries;
    }

    private static String describe(List<ProtectedPart> parts) {
        if (parts == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder("[");
        for (ProtectedPart p : parts) {
            sb.append('{')
                    .append(p.getTextInSourceSegment())
                    .append('|')
                    .append(p.getDetailsFromSourceFile())
                    .append('|')
                    .append(p.getReplacementWordsCountCalculation())
                    .append('|')
                    .append(p.getReplacementUniquenessCalculation())
                    .append('|')
                    .append(p.getReplacementMatchCalculation())
                    .append('}');
        }
        return sb.append(']').toString();
    }

    private static final class Result {
        final byte[] bytes;
        final String error;

        Result(byte[] bytes, String error) {
            this.bytes = bytes;
            this.error = error;
        }
    }

    private Result translate(
            AbstractFilter filter,
            File file,
            Map<String, String> options,
            FilterContext ctx,
            UnaryOperator<String> translator)
            throws Exception {
        File out = new File(outFile.getPath() + "-" + filter.getClass().getSimpleName());
        Files.deleteIfExists(out.toPath());
        String error = null;
        try {
            filter.translateFile(file, out, options, ctx, new ITranslateCallback() {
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
        } catch (Exception e) {
            error = e.getClass().getName() + ": " + Objects.toString(e.getMessage());
        }
        byte[] bytes = out.exists() ? Files.readAllBytes(out.toPath()) : new byte[0];
        return new Result(bytes, error);
    }
}
