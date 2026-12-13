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

import org.omegat.core.Core;
import org.omegat.util.OStrings;

/**
 * Plugin entry point referenced by {@code OmegaT-Plugins} in the jar manifest.
 *
 * <p>OmegaT calls {@link #loadPlugins()} on startup and {@link #unloadPlugins()} on shutdown. This class only touches
 * {@link Core} and {@link OStrings}, which exist in every OmegaT version, so that it can report an unsupported OmegaT
 * version instead of failing with a linkage error.
 */
public final class SphinxPoFilterPlugin {

    /** The oldest OmegaT version the filter is built and tested against. */
    static final int[] MIN_OMEGAT_VERSION = {6, 1, 1};

    private SphinxPoFilterPlugin() {}

    /** Called by OmegaT when the plugin is loaded. */
    public static void loadPlugins() {
        String version = OStrings.VERSION;
        if (!isSupportedVersion(version)) {
            Core.pluginLoadingError(SphinxPoStrings.getString("PLUGIN_UNSUPPORTED_VERSION", version));
            return;
        }
        try {
            Core.registerFilterClass(SphinxPoFilter.class);
        } catch (LinkageError e) {
            Core.pluginLoadingError(SphinxPoStrings.getString("PLUGIN_LOADING_ERROR", e.toString()));
        }
    }

    /** Called by OmegaT when the plugin is unloaded. */
    public static void unloadPlugins() {
        // nothing to do
    }

    /**
     * Whether an OmegaT version string such as {@code 6.1.1} is at least {@link #MIN_OMEGAT_VERSION}.
     *
     * <p>Only the leading digits of each dot-separated part are compared, so {@code 6.2.0-beta} reads as 6.2.0. A
     * string that cannot be read is treated as unsupported.
     */
    static boolean isSupportedVersion(String version) {
        if (version == null) {
            return false;
        }
        String[] parts = version.trim().split("\\.");
        for (int i = 0; i < MIN_OMEGAT_VERSION.length; i++) {
            int value = i < parts.length ? leadingNumber(parts[i]) : 0;
            if (value < 0) {
                return false;
            }
            if (value != MIN_OMEGAT_VERSION[i]) {
                return value > MIN_OMEGAT_VERSION[i];
            }
        }
        return true;
    }

    private static int leadingNumber(String part) {
        int end = 0;
        while (end < part.length() && Character.isDigit(part.charAt(end))) {
            end++;
        }
        if (end == 0 || end > 9) {
            return -1;
        }
        return Integer.parseInt(part.substring(0, end));
    }
}
