/*
 * OmegaT Sphinx PO filter plugin
 *
 * Copyright (C) 2026 Hiroshi Miura
 *
 * The OPENERS, CLOSERS and QUOTE_PAIRS tables are taken from docutils 0.23.1,
 * docutils/utils/punctuation_chars.py:
 *
 *   Copyright (C) 2011, 2017 Guenter Milde.
 *   Released under the terms of the 2-Clause BSD license, in short:
 *   Copying and distribution of this file, with or without modification,
 *   are permitted in any medium without royalty provided the copyright
 *   notice and this notice are preserved.
 *   This file is offered as-is, without any warranty.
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

import java.util.HashMap;
import java.util.Map;

/**
 * Character classes of the reStructuredText inline markup recognition rules, as implemented by docutils.
 *
 * <p>Rules 6 and 7 use Unicode general categories, with the exceptions docutils makes for common characters. Its
 * tables are generated from an older Unicode version, so they also differ for some characters of rarer scripts and
 * for punctuation added in later Unicode versions; those differences are not reproduced. Rule 5 uses the exact
 * opener/closer pairs of docutils.
 */
final class DocutilsPunctuation {

    /** Rule 6, ASCII part. */
    private static final String START_PRECEDING_ASCII = "-:/'\"<([{";

    /** Rule 7, ASCII part. */
    private static final String END_FOLLOWING_ASCII = "-.,:;!?\\/'\")]}>";

    /** Non-ASCII punctuation that docutils does not accept around inline markup: SECTION SIGN, PILCROW SIGN. */
    private static final String EXCLUDED = "\u00A7\u00B6";

    /** Ps characters docutils does not accept before a start-string: LEFT CEILING, LEFT FLOOR. */
    private static final String EXCLUDED_START = "\u2308\u230A";

    /** Pe characters docutils does not accept after an end-string: RIGHT CEILING, RIGHT FLOOR. */
    private static final String EXCLUDED_END = "\u2309\u230B";

    /** Ps characters docutils accepts after an end-string: SINGLE and DOUBLE LOW-9 QUOTATION MARK. */
    private static final String EXTRA_END = "\u201A\u201E";

    private static final String OPENERS =
            "\"'(<\\[{\u0F3A\u0F3C\u169B\u2045\u207D\u208D\u2329\u2768\u276A\u276C\u276E\u2770\u2772\u2774\u27C5\u27E6\u27E8"
                    + "\u27EA\u27EC\u27EE\u2983\u2985\u2987\u2989\u298B\u298D\u298F\u2991\u2993\u2995\u2997\u29D8\u29DA\u29FC\u2E22\u2E24\u2E26\u2E28\u3008\u300A\u300C"
                    + "\u300E\u3010\u3014\u3016\u3018\u301A\u301D\u301D\uFD3E\uFE17\uFE35\uFE37\uFE39\uFE3B\uFE3D\uFE3F\uFE41\uFE43\uFE47\uFE59\uFE5B\uFE5D\uFF08\uFF3B"
                    + "\uFF5B\uFF5F\uFF62\u00AB\u2018\u201C\u2039\u2E02\u2E04\u2E09\u2E0C\u2E1C\u2E20\u201A\u201E\u00BB\u2019\u201D\u203A\u2E03\u2E05\u2E0A\u2E0D\u2E1D"
                    + "\u2E21\u201B\u201F";

    private static final String CLOSERS =
            "\"')>\\]}\u0F3B\u0F3D\u169C\u2046\u207E\u208E\u232A\u2769\u276B\u276D\u276F\u2771\u2773\u2775\u27C6\u27E7\u27E9"
                    + "\u27EB\u27ED\u27EF\u2984\u2986\u2988\u298A\u298C\u298E\u2990\u2992\u2994\u2996\u2998\u29D9\u29DB\u29FD\u2E23\u2E25\u2E27\u2E29\u3009\u300B\u300D"
                    + "\u300F\u3011\u3015\u3017\u3019\u301B\u301E\u301F\uFD3F\uFE18\uFE36\uFE38\uFE3A\uFE3C\uFE3E\uFE40\uFE42\uFE44\uFE48\uFE5A\uFE5C\uFE5E\uFF09\uFF3D"
                    + "\uFF5D\uFF60\uFF63\u00BB\u2019\u201D\u203A\u2E03\u2E05\u2E0A\u2E0D\u2E1D\u2E21\u201B\u201F\u00AB\u2018\u201C\u2039\u2E02\u2E04\u2E09\u2E0C\u2E1C"
                    + "\u2E20\u201A\u201E";

    private static final Map<Character, String> QUOTE_PAIRS = new HashMap<>();

    static {
        QUOTE_PAIRS.put('\u00BB', "\u00BB");
        QUOTE_PAIRS.put('\u2018', "\u201A");
        QUOTE_PAIRS.put('\u2019', "\u2019");
        QUOTE_PAIRS.put('\u201A', "\u2018\u2019");
        QUOTE_PAIRS.put('\u201C', "\u201E");
        QUOTE_PAIRS.put('\u201E', "\u201C\u201D");
        QUOTE_PAIRS.put('\u201D', "\u201D");
        QUOTE_PAIRS.put('\u203A', "\u203A");
    }

    private DocutilsPunctuation() {}

    /** Rule 6: may {@code cp} (not whitespace) precede a start-string? */
    static boolean isStartPreceding(int cp) {
        if (cp < 128) {
            return START_PRECEDING_ASCII.indexOf(cp) >= 0;
        }
        if (EXCLUDED.indexOf(cp) >= 0 || EXCLUDED_START.indexOf(cp) >= 0) {
            return false;
        }
        int t = Character.getType(cp);
        return t == Character.DASH_PUNCTUATION
                || t == Character.OTHER_PUNCTUATION
                || t == Character.START_PUNCTUATION
                || t == Character.INITIAL_QUOTE_PUNCTUATION
                || t == Character.FINAL_QUOTE_PUNCTUATION;
    }

    /** Rule 7: may {@code cp} (not whitespace) follow an end-string? */
    static boolean isEndFollowing(int cp) {
        if (cp < 128) {
            return END_FOLLOWING_ASCII.indexOf(cp) >= 0;
        }
        if (EXCLUDED.indexOf(cp) >= 0 || EXCLUDED_END.indexOf(cp) >= 0) {
            return false;
        }
        if (EXTRA_END.indexOf(cp) >= 0) {
            return true;
        }
        int t = Character.getType(cp);
        return t == Character.DASH_PUNCTUATION
                || t == Character.OTHER_PUNCTUATION
                || t == Character.END_PUNCTUATION
                || t == Character.INITIAL_QUOTE_PUNCTUATION
                || t == Character.FINAL_QUOTE_PUNCTUATION;
    }

    /** Rule 5: docutils {@code match_chars(c1, c2)}, are {@code c1} and {@code c2} a matching open/close pair? */
    static boolean isMatchingPair(int c1, int c2) {
        int i = c1 > 0xFFFF ? -1 : OPENERS.indexOf(c1);
        if (i < 0) {
            return false;
        }
        if (CLOSERS.charAt(i) == c2) {
            return true;
        }
        String pairs = QUOTE_PAIRS.get((char) c1);
        return pairs != null && c2 <= 0xFFFF && pairs.indexOf(c2) >= 0;
    }
}
