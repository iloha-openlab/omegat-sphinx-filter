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

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import tokyo.northside.omegat.filters.sphinxpo.markup.RoleSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

/** The reStructuredText options of the dialog. Needs a display; skipped when headless (as in CI). */
public class SphinxPoOptionsDialogTest {

    @Rule
    public final LocaleRule localeRule = new LocaleRule(Locale.ENGLISH);

    @Before
    public void needsDisplay() {
        assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
    }

    @Test
    public void testDefaults() throws Exception {
        Map<String, String> result = runDialog(Collections.emptyMap(), d -> {
            assertEquals(0, labelled(d, MARKUP_LABEL).getSelectedIndex());
            assertEquals(
                    RoleSet.DEFAULT_NON_TRANSLATABLE_ROLES_LIST,
                    find(d, JTextField.class, null).getText());
            assertEquals(0, labelled(d, DEFAULT_ROLE_LABEL).getSelectedIndex());
            assertEquals(0, labelled(d, CJK_LABEL).getSelectedIndex());
        });
        assertEquals(SphinxPoFilter.INLINE_MARKUP_AUTO, result.get(SphinxPoFilter.OPTION_INLINE_MARKUP));
        assertEquals(
                RoleSet.DEFAULT_NON_TRANSLATABLE_ROLES_LIST,
                result.get(SphinxPoFilter.OPTION_RST_NON_TRANSLATABLE_ROLES));
        assertEquals(SphinxPoFilter.RST_DEFAULT_ROLE_PROTECT, result.get(SphinxPoFilter.OPTION_RST_DEFAULT_ROLE));
        assertEquals(SphinxPoFilter.RST_CJK_BOUNDARY_OFF, result.get(SphinxPoFilter.OPTION_RST_CJK_BOUNDARY));
        // the options of the built-in filter are still saved
        assertEquals("false", result.get(SphinxPoFilter.OPTION_FORMAT_MONOLINGUAL));
    }

    @Test
    public void testLoadAndSave() throws Exception {
        Map<String, String> options = new HashMap<>();
        options.put(SphinxPoFilter.OPTION_INLINE_MARKUP, SphinxPoFilter.INLINE_MARKUP_NONE);
        options.put(SphinxPoFilter.OPTION_RST_NON_TRANSLATABLE_ROLES, "ref,doc");
        options.put(SphinxPoFilter.OPTION_RST_DEFAULT_ROLE, SphinxPoFilter.RST_DEFAULT_ROLE_TRANSLATE);
        options.put(SphinxPoFilter.OPTION_RST_CJK_BOUNDARY, SphinxPoFilter.RST_CJK_BOUNDARY_WARN);
        Map<String, String> result = runDialog(options, d -> {
            JComboBox<?> markup = labelled(d, MARKUP_LABEL);
            JTextField roles = find(d, JTextField.class, null);
            JComboBox<?> defaultRole = labelled(d, DEFAULT_ROLE_LABEL);
            assertEquals(3, markup.getSelectedIndex());
            assertFalse("disabled while markup handling is off", roles.isEnabled());
            assertEquals("ref,doc", roles.getText());
            assertEquals(1, defaultRole.getSelectedIndex());
            JComboBox<?> cjk = labelled(d, CJK_LABEL);
            assertEquals(1, cjk.getSelectedIndex());
            assertFalse(cjk.isEnabled());

            // MyST: the roles apply, the reStructuredText options do not
            markup.setSelectedIndex(2);
            assertTrue(roles.isEnabled());
            assertFalse(defaultRole.isEnabled());
            assertFalse(cjk.isEnabled());

            markup.setSelectedIndex(1);
            assertTrue(roles.isEnabled());
            assertTrue(defaultRole.isEnabled());
            roles.setText(" guilabel, py:* ");
            defaultRole.setSelectedIndex(0);
            assertTrue(cjk.isEnabled());
            cjk.setSelectedIndex(2);
        });
        assertEquals(SphinxPoFilter.INLINE_MARKUP_RST, result.get(SphinxPoFilter.OPTION_INLINE_MARKUP));
        assertEquals("guilabel, py:*", result.get(SphinxPoFilter.OPTION_RST_NON_TRANSLATABLE_ROLES));
        assertEquals(SphinxPoFilter.RST_DEFAULT_ROLE_PROTECT, result.get(SphinxPoFilter.OPTION_RST_DEFAULT_ROLE));
        assertEquals(SphinxPoFilter.RST_CJK_BOUNDARY_FIX, result.get(SphinxPoFilter.OPTION_RST_CJK_BOUNDARY));
    }

    @Test
    public void testResetRoles() throws Exception {
        Map<String, String> result = runDialog(
                Collections.singletonMap(SphinxPoFilter.OPTION_RST_NON_TRANSLATABLE_ROLES, ""),
                d -> find(d, AbstractButton.class, "Defaults").doClick());
        assertEquals(
                RoleSet.DEFAULT_NON_TRANSLATABLE_ROLES_LIST,
                result.get(SphinxPoFilter.OPTION_RST_NON_TRANSLATABLE_ROLES));
    }

    @Test
    public void testUnknownInlineMarkupIsAuto() throws Exception {
        Map<String, String> result = runDialog(
                Collections.singletonMap(SphinxPoFilter.OPTION_INLINE_MARKUP, "markdown"),
                d -> assertEquals(0, labelled(d, MARKUP_LABEL).getSelectedIndex()));
        assertEquals(SphinxPoFilter.INLINE_MARKUP_AUTO, result.get(SphinxPoFilter.OPTION_INLINE_MARKUP));
    }

    // ------------------------------------------------------------------ helpers

    private interface DialogAction {
        void run(SphinxPoOptionsDialog dialog) throws Exception;
    }

    /** Opens the dialog without showing it, runs the action, presses OK and returns the options. */
    private static Map<String, String> runDialog(Map<String, String> options, DialogAction action) throws Exception {
        List<Map<String, String>> result = new ArrayList<>();
        List<Throwable> errors = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            SphinxPoOptionsDialog dialog = new SphinxPoOptionsDialog(null, options);
            try {
                action.run(dialog);
                find(dialog, AbstractButton.class, "OK").doClick();
                assertEquals(SphinxPoOptionsDialog.RET_OK, dialog.getReturnStatus());
                result.add(dialog.getOptions());
            } catch (Throwable t) {
                errors.add(t);
            } finally {
                dialog.dispose();
            }
        });
        if (!errors.isEmpty()) {
            Throwable t = errors.get(0);
            if (t instanceof Exception) {
                throw (Exception) t;
            }
            throw (Error) t;
        }
        return result.get(0);
    }

    /** First component of a type, with the given button text (mnemonic markers removed) when text is not null. */
    private static <T extends Component> T find(Container root, Class<T> type, String text) {
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)
                    && (text == null || (c instanceof AbstractButton && text.equals(((AbstractButton) c).getText())))) {
                return type.cast(c);
            }
            if (c instanceof Container) {
                T found = findOrNull((Container) c, type, text);
                if (found != null) {
                    return found;
                }
            }
        }
        throw new AssertionError("not found: " + type.getSimpleName() + " " + text);
    }

    private static final String CJK_LABEL = "Markup touching CJK text in translations:";
    private static final String MARKUP_LABEL = "Inline markup to protect:";
    private static final String DEFAULT_ROLE_LABEL = "Interpreted text without role (`text`):";

    /** The combo box of the label with the given text. */
    private static JComboBox<?> labelled(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof javax.swing.JLabel && text.equals(((javax.swing.JLabel) c).getText())) {
                return (JComboBox<?>) ((javax.swing.JLabel) c).getLabelFor();
            }
            if (c instanceof Container) {
                try {
                    return labelled((Container) c, text);
                } catch (AssertionError e) {
                    // not in this container
                }
            }
        }
        throw new AssertionError("no label: " + text);
    }

    private static <T extends Component> T findOrNull(Container root, Class<T> type, String text) {
        try {
            return find(root, type, text);
        } catch (AssertionError e) {
            return null;
        }
    }
}
