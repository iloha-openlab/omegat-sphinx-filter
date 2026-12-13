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
import java.util.List;
import java.util.TreeSet;

/**
 * Escaped whitespace ({@code "\ "}) at inline markup that touches CJK text.
 *
 * <p>The inline markup recognition rules 6 and 7 of reStructuredText require that a start-string is preceded by
 * whitespace, a delimiter or an opening punctuation character, and that an end-string is followed by whitespace, a
 * delimiter or a closing punctuation character. CJK text has no spaces between words, so markup written into a
 * Japanese, Chinese or Korean sentence, as in {@code この``from``句は}, is not recognized. An escaped whitespace
 * between them is removed by docutils and makes the markup recognized: {@code この\ ``from``\ 句は}.
 *
 * <p>The caller knows where markup is (in a translation, where the filter put it back); this class decides where
 * {@code "\ "} is needed:
 *
 * <ul>
 *   <li>only where a CJK letter or digit ({@link #isCjk(int)}) touches the markup: whitespace and punctuation,
 *       CJK punctuation included, are recognized by the rules already, and other scripts are left as the
 *       translator wrote them;
 *   <li>never twice: after {@code "\ "} the neighbouring character is a space or a backslash, which is not CJK.
 * </ul>
 */
public final class CjkBoundary {

    private static final String ESCAPED_SPACE = "\\ ";

    private CjkBoundary() {}

    /**
     * Positions where {@code "\ "} is needed.
     *
     * @param text the text
     * @param starts the position of the first character of each markup
     * @param ends the position after the last character of each markup
     * @return the positions, ascending and distinct
     */
    public static List<Integer> insertionPoints(String text, int[] starts, int[] ends) {
        TreeSet<Integer> points = new TreeSet<>();
        for (int start : starts) {
            if (start > 0 && start <= text.length() && isCjk(text.codePointBefore(start))) {
                points.add(start);
            }
        }
        for (int end : ends) {
            if (end >= 0 && end < text.length() && isCjk(text.codePointAt(end))) {
                points.add(end);
            }
        }
        return new ArrayList<>(points);
    }

    /** Whether any {@code "\ "} is needed; see {@link #insertionPoints(String, int[], int[])}. */
    public static boolean needsFix(String text, int[] starts, int[] ends) {
        return !insertionPoints(text, starts, ends).isEmpty();
    }

    /**
     * Inserts {@code "\ "} where it is needed; see {@link #insertionPoints(String, int[], int[])}.
     *
     * @return the text with the insertions, or the text itself when none is needed
     */
    public static String fix(String text, int[] starts, int[] ends) {
        List<Integer> points = insertionPoints(text, starts, ends);
        if (points.isEmpty()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length() + points.size() * ESCAPED_SPACE.length());
        int pos = 0;
        for (int point : points) {
            sb.append(text, pos, point).append(ESCAPED_SPACE);
            pos = point;
        }
        return sb.append(text, pos, text.length()).toString();
    }

    /**
     * Whether a character is a CJK letter or digit: Han, Hiragana, Katakana, Hangul and Bopomofo letters, the
     * marks used as letters in them (prolonged sound mark, iteration marks), and the fullwidth and halfwidth forms
     * of letters and digits. Punctuation and spaces are not.
     */
    public static boolean isCjk(int codePoint) {
        int type = Character.getType(codePoint);
        if (!Character.isLetterOrDigit(codePoint) && type != Character.LETTER_NUMBER) {
            return false;
        }
        switch (Character.UnicodeScript.of(codePoint)) {
            case HAN:
            case HIRAGANA:
            case KATAKANA:
            case HANGUL:
            case BOPOMOFO:
                return true;
            default:
                break;
        }
        // letters of script Common used in CJK text, such as the prolonged sound mark, and fullwidth letters
        Character.UnicodeBlock block = Character.UnicodeBlock.of(codePoint);
        return block == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
                || block == Character.UnicodeBlock.KATAKANA
                || block == Character.UnicodeBlock.HIRAGANA
                || block == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION;
    }
}
