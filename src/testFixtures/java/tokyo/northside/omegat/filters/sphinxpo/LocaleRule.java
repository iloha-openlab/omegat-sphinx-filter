/*
 * OmegaT Sphinx PO filter plugin
 *
 * Copyright (C) 2026 Hiroshi Miura
 *
 * Based on org.omegat.util.LocaleRule from OmegaT v6.1.1 test fixtures
 * (commit 9a3f591191cf450c60d8312650a039c3aae06c67), which is not shipped in OmegaT.jar.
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

import org.omegat.util.OStrings;

import java.util.Locale;

import org.junit.rules.TestRule;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;

/**
 * JUnit rule that forces the default locale (and OmegaT's string bundle) during a test.
 *
 * <p>The plugin's own bundle follows {@link Locale#getDefault()}, so it needs no reload.
 */
public class LocaleRule implements TestRule {
    private final Locale testLocale;

    public LocaleRule(Locale locale) {
        this.testLocale = locale;
    }

    @Override
    public Statement apply(Statement base, Description description) {
        return new Statement() {
            @Override
            public void evaluate() throws Throwable {
                Locale originalLocale = Locale.getDefault();
                Locale.setDefault(testLocale);
                OStrings.loadBundle(testLocale);
                try {
                    base.evaluate();
                } finally {
                    Locale.setDefault(originalLocale);
                    OStrings.loadBundle(originalLocale);
                }
            }
        };
    }
}
