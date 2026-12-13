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
package tokyo.northside.omegat.filters.sphinxpo.markup;

import java.util.Arrays;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** Tests of {@link MarkupSyntax#fromReferences(String)}. */
public class MarkupSyntaxTest {

    @Test
    public void testRst() {
        assertEquals(MarkupSyntax.RST, MarkupSyntax.fromReferences("../../docs/foo.rst:12"));
        assertEquals(MarkupSyntax.RST, MarkupSyntax.fromReferences("../../a.rst:1 ../../b.rst:20\n../../c.RST:3\n"));
        // msgcat --add-location=file writes no line number
        assertEquals(MarkupSyntax.RST, MarkupSyntax.fromReferences("../../docs/foo.rst"));
    }

    @Test
    public void testMyst() {
        assertEquals(MarkupSyntax.MYST, MarkupSyntax.fromReferences("../../intro/overview.md:5"));
        assertEquals(MarkupSyntax.MYST, MarkupSyntax.fromReferences("../../a.md:1 ../../nb/b.ipynb:30001"));
    }

    @Test
    public void testNotDetermined() {
        assertNull("no reference", MarkupSyntax.fromReferences(null));
        assertNull("no reference", MarkupSyntax.fromReferences(""));
        assertNull("no reference", MarkupSyntax.fromReferences("\n"));
        assertNull("mixed", MarkupSyntax.fromReferences("../../a.rst:1 ../../b.md:2"));
        assertNull("mixed", MarkupSyntax.fromReferences("../../a.rst:1\n../../b.md:2\n"));
        assertNull("other file", MarkupSyntax.fromReferences("../../conf.py:3"));
        assertNull("other file", MarkupSyntax.fromReferences("../../a.txt:3"));
        // autodoc and sphinx-click, as written in the LinkML documentation
        assertNull(MarkupSyntax.fromReferences(
                "../../packages/linkml/src/linkml/utils/sqlutils.py:docstring of linkml.utils.sqlutils.SQLStore:1"));
        assertNull(MarkupSyntax.fromReferences("../../docstring of linkml.utils.sqlutils.SQLStore.use_memory:1"));
        assertNull(MarkupSyntax.fromReferences("../../linkml generate owl:1"));
        // one unknown reference makes the entry unknown
        assertNull(MarkupSyntax.fromReferences("../../a.rst:1 ../../docstring of x.y:1"));
    }

    @Test
    public void testPaths() {
        assertEquals(
                Arrays.asList("../../a.rst", "../../linkml generate owl", "../../b.md"),
                MarkupSyntax.paths("../../a.rst:1 ../../linkml generate owl:1\n../../b.md:3"));
        // a wrapped reference without line number at the end of the line stays unknown
        assertEquals(
                Arrays.asList("../../docstring linkml.x.y", "of"),
                MarkupSyntax.paths("../../docstring linkml.x.y:1 of"));
    }
}
