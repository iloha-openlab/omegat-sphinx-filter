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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sphinx roles and how their content is treated. reStructuredText ({@code :ref:`label`}) and MyST ({@code
 * {ref}`label`}) call the same Sphinx roles, so both share one configuration.
 *
 * <p>Instances are immutable and thread-safe.
 */
public final class RoleSet {

    /**
     * Roles whose content is not translated, by default, as a comma separated list in the order to show to users.
     *
     * <p>Besides Sphinx's reference roles, it holds the roles for code and objects of the standard (Python) domain
     * and {@code *:*}, which matches every role with an explicit domain ({@code :py:func:}, {@code :c:macro:}).
     */
    public static final String DEFAULT_NON_TRANSLATABLE_ROLES_LIST = "ref,doc,numref,kbd,file,envvar,option,program,"
            + "term,abbr,download,math,class,func,meth,attr,mod,data,const,exc,obj,samp,command,code,*:*";

    /** {@link #DEFAULT_NON_TRANSLATABLE_ROLES_LIST} as a set. */
    public static final Set<String> DEFAULT_NON_TRANSLATABLE_ROLES =
            Collections.unmodifiableSet(parseRoleList(DEFAULT_NON_TRANSLATABLE_ROLES_LIST));

    /**
     * Sphinx cross-reference roles that accept an explicit title, {@code :ref:`Title <target>`}. When such a role is
     * non-translatable, the title is still translated. Roles with a domain ({@code py:func}) are cross-reference roles
     * as well.
     *
     * <p>A fixed list chosen from Sphinx's XRefRole-based roles.
     */
    public static final Set<String> EXPLICIT_TITLE_ROLES = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList("ref", "doc", "numref", "term", "download", "keyword", "option", "envvar", "token", "any")));

    /** Sphinx {@code explicit_title_re}: {@code ^(.+?)\s*(?<!\x00)<(.*?)>$}. */
    private static final Pattern EXPLICIT_TITLE = Pattern.compile("^(.+?)\\s*(?<!\\\\)<(.*?)>$", Pattern.DOTALL);

    private final Set<String> nonTranslatableRoles;
    private final Set<String> exactRoles;
    private final List<Pattern> wildcardRoles;

    /** Uses {@link #DEFAULT_NON_TRANSLATABLE_ROLES}. */
    public RoleSet() {
        this(DEFAULT_NON_TRANSLATABLE_ROLES);
    }

    /**
     * @param nonTranslatableRoles role names whose content is not translated; compared case-insensitively. A name
     *     may contain {@code *}, which matches any characters: {@code py:*}, {@code *:*}.
     */
    public RoleSet(Collection<String> nonTranslatableRoles) {
        Set<String> roles = new HashSet<>();
        Set<String> exact = new HashSet<>();
        List<Pattern> wildcards = new ArrayList<>();
        for (String r : nonTranslatableRoles) {
            String name = r.toLowerCase(Locale.ROOT);
            roles.add(name);
            if (name.indexOf('*') >= 0) {
                wildcards.add(Pattern.compile(globToRegex(name)));
            } else {
                exact.add(name);
            }
        }
        this.nonTranslatableRoles = Collections.unmodifiableSet(roles);
        this.exactRoles = exact;
        this.wildcardRoles = wildcards;
    }

    private static String globToRegex(String glob) {
        StringBuilder regex = new StringBuilder();
        int from = 0;
        for (int k = glob.indexOf('*'); k >= 0; k = glob.indexOf('*', from)) {
            regex.append(Pattern.quote(glob.substring(from, k))).append(".*");
            from = k + 1;
        }
        return regex.append(Pattern.quote(glob.substring(from))).toString();
    }

    /**
     * Parses a comma separated list of role names, as stored in a filter option.
     *
     * @param list comma separated names, may be null
     * @return names in lower case, without blanks and empty items
     */
    public static Set<String> parseRoleList(String list) {
        Set<String> roles = new HashSet<>();
        if (list != null) {
            for (String r : list.split(",")) {
                String name = r.trim().toLowerCase(Locale.ROOT);
                if (!name.isEmpty()) {
                    roles.add(name);
                }
            }
        }
        return roles;
    }

    /** The role names whose content is not translated, in lower case, as configured. */
    public Set<String> getNonTranslatableRoles() {
        return nonTranslatableRoles;
    }

    /** Whether the content of a role (name in lower case) is not translated. */
    public boolean isNonTranslatable(String name) {
        if (exactRoles.contains(name)) {
            return true;
        }
        for (Pattern p : wildcardRoles) {
            if (p.matcher(name).matches()) {
                return true;
            }
        }
        return false;
    }

    /** Whether a role (name in lower case) accepts an explicit title, {@code Title <target>}. */
    public static boolean hasExplicitTitle(String name) {
        return EXPLICIT_TITLE_ROLES.contains(name) || name.indexOf(':') >= 0;
    }

    /**
     * Classifies a role and its content.
     *
     * <ul>
     *   <li>A translatable role: the content is translated.
     *   <li>A non-translatable role with an explicit title ({@code Title <target>}): the title is translated, the
     *       target is protected.
     *   <li>Other non-translatable roles: the whole role is protected.
     * </ul>
     *
     * @param text the whole text
     * @param start start of the role markup
     * @param end end of the role markup
     * @param contentStart start of the content between the backquotes
     * @param contentEnd end of the content between the backquotes
     * @param role role name as written
     * @return the span of the role
     */
    public MarkupSpan classify(String text, int start, int end, int contentStart, int contentEnd, String role) {
        String name = role.toLowerCase(Locale.ROOT);
        if (!isNonTranslatable(name)) {
            return new MarkupSpan(start, end, contentStart, contentEnd, MarkupSpan.Kind.ROLE, true, name, null);
        }
        String content = text.substring(contentStart, contentEnd);
        if (hasExplicitTitle(name)) {
            Matcher m = EXPLICIT_TITLE.matcher(content);
            if (m.matches()) {
                return new MarkupSpan(
                        start,
                        end,
                        contentStart,
                        contentStart + m.end(1),
                        MarkupSpan.Kind.ROLE,
                        true,
                        name,
                        m.group(2));
            }
        }
        return new MarkupSpan(start, end, contentStart, contentEnd, MarkupSpan.Kind.ROLE, false, name, content);
    }
}
