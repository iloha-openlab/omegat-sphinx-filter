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

import org.omegat.filters2.master.PluginUtils;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SphinxPoFilterPluginTest {

    @Test
    public void testLoadPluginsRegistersFilter() {
        PluginUtils.getFilterClasses().remove(SphinxPoFilter.class);
        SphinxPoFilterPlugin.loadPlugins();
        assertTrue(PluginUtils.getFilterClasses().contains(SphinxPoFilter.class));
        PluginUtils.getFilterClasses().remove(SphinxPoFilter.class);
    }

    @Test
    public void testSupportedVersions() {
        assertTrue(SphinxPoFilterPlugin.isSupportedVersion("6.1.1"));
        assertTrue(SphinxPoFilterPlugin.isSupportedVersion("6.1.2"));
        assertTrue(SphinxPoFilterPlugin.isSupportedVersion("6.2.0"));
        assertTrue(SphinxPoFilterPlugin.isSupportedVersion("6.2.0-beta"));
        assertTrue(SphinxPoFilterPlugin.isSupportedVersion("7.0"));
        assertTrue(SphinxPoFilterPlugin.isSupportedVersion("10.0.0"));
    }

    @Test
    public void testUnsupportedVersions() {
        assertFalse(SphinxPoFilterPlugin.isSupportedVersion("6.1.0"));
        assertFalse(SphinxPoFilterPlugin.isSupportedVersion("6.1"));
        assertFalse(SphinxPoFilterPlugin.isSupportedVersion("6.0.1"));
        assertFalse(SphinxPoFilterPlugin.isSupportedVersion("5.7.1"));
        assertFalse(SphinxPoFilterPlugin.isSupportedVersion(""));
        assertFalse(SphinxPoFilterPlugin.isSupportedVersion("dev"));
        assertFalse(SphinxPoFilterPlugin.isSupportedVersion(null));
    }
}
