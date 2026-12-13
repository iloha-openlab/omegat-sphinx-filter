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

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests of {@link CjkBoundary}. Markup is given by the position of its first character and of the character after
 * it; the tests mark them with ⟦ and ⟧ in the input, which are removed before the call.
 */
public class CjkBoundaryTest {

    // ---------------------------------------------------------------- needs "\ "

    @Test
    public void testInsertsAroundMarkupTouchingCjk() {
        // rules 6 and 7: a Japanese letter (Lo) neither precedes a start-string nor follows an end-string
        assertFix("この⟦``from``⟧句は", "この\\ ``from``\\ 句は");
        assertFix("保存は⟦:guilabel:`保存`⟧です", "保存は\\ :guilabel:`保存`\\ です");
        assertFix("脚注⟦[1]_⟧です", "脚注\\ [1]_\\ です");
    }

    @Test
    public void testInsertsOnOneSideOnly() {
        assertFix("この⟦``from``⟧ 句は", "この\\ ``from`` 句は");
        assertFix("この ⟦``from``⟧句は", "この ``from``\\ 句は");
        // the start of the text and the end of the text need nothing
        assertFix("⟦``from``⟧句は", "``from``\\ 句は");
        assertFix("この⟦``from``⟧", "この\\ ``from``");
    }

    @Test
    public void testScripts() {
        assertFix("カタカナ⟦*強調*⟧カナ", "カタカナ\\ *強調*\\ カナ");
        assertFix("ひらがな⟦*強調*⟧かな", "ひらがな\\ *強調*\\ かな");
        assertFix("한국어⟦**굵게**⟧입니다", "한국어\\ **굵게**\\ 입니다");
        assertFix("中文⟦``code``⟧文字", "中文\\ ``code``\\ 文字");
        // prolonged sound mark (script Common) and iteration mark
        assertFix("データー⟦``x``⟧々", "データー\\ ``x``\\ 々");
        // fullwidth letters and digits
        assertFix("ＡＢＣ⟦``x``⟧１２３", "ＡＢＣ\\ ``x``\\ １２３");
        // a supplementary character (CJK Extension B)
        assertFix("𠮷⟦``x``⟧𠮷", "𠮷\\ ``x``\\ 𠮷");
    }

    @Test
    public void testSeveralMarkups() {
        assertFix(
                "⟦:menuselection:`編集 --> 設定`⟧で⟦:guilabel:`設定`⟧ダイアログ",
                ":menuselection:`編集 --> 設定`\\ で\\ :guilabel:`設定`\\ ダイアログ");
        // adjacent markups: nothing between them
        assertFix("あ⟦``a``⟧⟦:ref:`b`⟧い", "あ\\ ``a``:ref:`b`\\ い");
    }

    // ---------------------------------------------------------------- no "\ "

    @Test
    public void testRecognizedNeighboursNeedNothing() {
        // whitespace
        assertFix("この ⟦``from``⟧ 句は", "この ``from`` 句は");
        // CJK punctuation is recognized by rules 6 and 7 (Ps, Pe, Po)
        assertFix("「⟦``from``⟧」", "「``from``」");
        assertFix("（⟦``from``⟧）、⟦``to``⟧。", "（``from``）、``to``。");
        // a fullwidth punctuation mark
        assertFix("：⟦``x``⟧！", "：``x``！");
    }

    @Test
    public void testOtherScriptsAreLeftAlone() {
        // not a CJK boundary: the translator's choice, not ours to change
        assertFix("a⟦``x``⟧b", "a``x``b");
        assertFix("é⟦``x``⟧ü", "é``x``ü");
    }

    @Test
    public void testAlreadyEscaped() {
        assertFix("この\\ ⟦``from``⟧\\ 句は", "この\\ ``from``\\ 句は");
        assertFix("この\\ ⟦``from``⟧句は", "この\\ ``from``\\ 句は");
    }

    // ---------------------------------------------------------------- API

    @Test
    public void testPositions() {
        String text = "この``from``句は";
        assertEquals(Arrays.asList(2, 10), CjkBoundary.insertionPoints(text, new int[] {2}, new int[] {10}));
        assertTrue(CjkBoundary.needsFix(text, new int[] {2}, new int[] {10}));
        assertFalse(CjkBoundary.needsFix("この ``from`` 句は", new int[] {3}, new int[] {11}));
        assertEquals(Collections.emptyList(), CjkBoundary.insertionPoints("", new int[0], new int[0]));
    }

    @Test
    public void testSamePositionOnce() {
        // a start and an end at the same position between two CJK letters give one "\ "
        assertEquals("あ\\ い", CjkBoundary.fix("あい", new int[] {1}, new int[] {1}));
    }

    @Test
    public void testIsCjk() {
        assertTrue(CjkBoundary.isCjk('漢'));
        assertTrue(CjkBoundary.isCjk('か'));
        assertTrue(CjkBoundary.isCjk('カ'));
        assertTrue(CjkBoundary.isCjk('ｶ'));
        assertTrue(CjkBoundary.isCjk('한'));
        assertTrue(CjkBoundary.isCjk('ー'));
        assertTrue(CjkBoundary.isCjk('Ａ'));
        assertFalse(CjkBoundary.isCjk('、'));
        assertFalse(CjkBoundary.isCjk('「'));
        assertFalse(CjkBoundary.isCjk('！'));
        assertFalse(CjkBoundary.isCjk('a'));
        assertFalse(CjkBoundary.isCjk(' '));
        assertFalse(CjkBoundary.isCjk('　'));
    }

    // ---------------------------------------------------------------- helpers

    private static void assertFix(String marked, String expected) {
        StringBuilder text = new StringBuilder();
        java.util.List<Integer> starts = new java.util.ArrayList<>();
        java.util.List<Integer> ends = new java.util.ArrayList<>();
        for (int i = 0; i < marked.length(); i++) {
            char c = marked.charAt(i);
            if (c == '⟦') {
                starts.add(text.length());
            } else if (c == '⟧') {
                ends.add(text.length());
            } else {
                text.append(c);
            }
        }
        assertEquals(
                marked,
                expected,
                CjkBoundary.fix(
                        text.toString(),
                        starts.stream().mapToInt(Integer::intValue).toArray(),
                        ends.stream().mapToInt(Integer::intValue).toArray()));
    }
}
