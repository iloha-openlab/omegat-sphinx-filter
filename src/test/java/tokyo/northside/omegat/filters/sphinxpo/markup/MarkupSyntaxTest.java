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
        assertNull("MyST and generated", MarkupSyntax.fromReferences("../../b.md:2 ../../docstring of x.y:1"));
    }

    @Test
    public void testGenerated() {
        // autodoc and sphinx-click write no source file; they produce reStructuredText
        assertEquals(
                MarkupSyntax.RST,
                MarkupSyntax.fromReferences("../../packages/linkml/src/linkml/utils/sqlutils.py:docstring of"
                        + " linkml.utils.sqlutils.SQLStore:1"));
        assertEquals(
                MarkupSyntax.RST,
                MarkupSyntax.fromReferences("../../docstring of linkml.utils.sqlutils.SQLStore.use_memory:1"));
        assertEquals(MarkupSyntax.RST, MarkupSyntax.fromReferences("../../linkml generate owl:1"));
        assertEquals(MarkupSyntax.RST, MarkupSyntax.fromReferences("../../a.rst:1 ../../docstring of x.y:1"));
        // sphinx-click, as written in the LinkML documentation (cli.po)
        assertEquals(
                MarkupSyntax.RST,
                MarkupSyntax.fromReferences("(full) ../../linkml cli:1 config csv:1 doc:1 erdiagram:1 excel:1\n"
                        + "gen-pandera:1 generate golang:1 golr-views:1 graphql:1 graphviz:1 java:1\n"
                        + "sqlvalidation:1 sssom:1 summary:1 terminusdb:1 yaml:1 yarrrml:1\n"));
        assertEquals(MarkupSyntax.RST, MarkupSyntax.fromReferences("../../conf.py:3"));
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
