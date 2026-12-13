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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The markup packages must not depend on OmegaT nor on the filter, so that they can be moved into OmegaT as they
 * are.
 */
public class PackageIndependenceTest {

    private static final Path SOURCES = Paths.get("src/main/java/tokyo/northside/omegat/filters/sphinxpo");

    @Test
    public void testNoOmegaTImports() throws IOException {
        for (String pkg : new String[] {"markup", "rst", "myst"}) {
            List<Path> sources;
            try (Stream<Path> files = Files.list(SOURCES.resolve(pkg))) {
                sources = files.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
            }
            assertFalse(pkg, sources.isEmpty());
            for (Path source : sources) {
                String code = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
                assertTrue(source + " refers to OmegaT", !code.contains("org.omegat"));
                assertTrue(
                        source + " refers to the filter package",
                        !code.matches("(?s).*import\\s+tokyo\\.northside\\.omegat\\.filters\\.sphinxpo\\.[A-Z].*"));
            }
        }
    }
}
