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

import org.omegat.util.StringUtil;

import java.util.ResourceBundle;

/**
 * Localized strings of the plugin, a replacement of OmegaT's {@code OStrings} for the keys the copied PO filter
 * uses.
 *
 * <p>The bundle is looked up on each call, so it follows {@link java.util.Locale#getDefault()}; the JDK caches it.
 */
public final class SphinxPoStrings {

    private static final String BUNDLE_NAME = "tokyo.northside.omegat.filters.sphinxpo.Bundle";

    private SphinxPoStrings() {}

    /** Returns the localized string for a key. */
    public static String getString(String key) {
        return ResourceBundle.getBundle(BUNDLE_NAME).getString(key);
    }

    /** Returns the localized string for a key, formatted as {@code OStrings.getString(key, args)} does. */
    public static String getString(String key, Object... formatArgs) {
        return StringUtil.format(getString(key), formatArgs);
    }
}
