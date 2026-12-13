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

import java.util.Objects;

/**
 * One piece of inline markup found in a text.
 *
 * <p>The span covers {@code [start, end)} of the text. Inside it, {@code [contentStart, contentEnd)} is the content:
 * when {@link #isTranslatableContent()} is true, the content is to be translated and only the prefix {@code [start,
 * contentStart)} and the suffix {@code [contentEnd, end)} are markup to protect; otherwise the whole span is to be
 * protected and the content range is only informative.
 */
public final class MarkupSpan {

    /** Kinds of inline markup. */
    public enum Kind {
        /** {@code ``literal``} */
        LITERAL,
        /** {@code `text`} with the default role */
        INTERPRETED,
        /** {@code :role:`text`} or {@code `text`:role:} */
        ROLE,
        /** {@code `text`_}, {@code `text`__}, {@code `Text <uri>`_} */
        HYPERLINK_REFERENCE,
        /** {@code |name|}, {@code |name|_}, {@code |name|__} */
        SUBSTITUTION_REFERENCE,
        /** {@code [1]_}, {@code [#]_}, {@code [#name]_}, {@code [*]_} */
        FOOTNOTE_REFERENCE,
        /** {@code [CIT2002]_} */
        CITATION_REFERENCE,
        /** {@code **strong**} */
        STRONG,
        /** {@code *emphasis*} */
        EMPHASIS
    }

    private final int start;
    private final int end;
    private final int contentStart;
    private final int contentEnd;
    private final Kind kind;
    private final boolean translatableContent;
    private final String role;
    private final String target;

    /**
     * Creates a span.
     *
     * @param start start of the span, inclusive
     * @param end end of the span, exclusive
     * @param contentStart start of the content, inclusive
     * @param contentEnd end of the content, exclusive
     * @param kind kind of markup
     * @param translatableContent whether the content is to be translated
     * @param role role name in lower case for {@link Kind#ROLE}, otherwise null
     * @param target link target, URI, label, substitution name or footnote label, or null
     */
    public MarkupSpan(
            int start,
            int end,
            int contentStart,
            int contentEnd,
            Kind kind,
            boolean translatableContent,
            String role,
            String target) {
        if (start < 0 || start > contentStart || contentStart > contentEnd || contentEnd > end) {
            throw new IllegalArgumentException(
                    "invalid range: " + start + ", " + contentStart + ", " + contentEnd + ", " + end);
        }
        this.start = start;
        this.end = end;
        this.contentStart = contentStart;
        this.contentEnd = contentEnd;
        this.kind = Objects.requireNonNull(kind);
        this.translatableContent = translatableContent;
        this.role = role;
        this.target = target;
    }

    public int getStart() {
        return start;
    }

    public int getEnd() {
        return end;
    }

    public int getContentStart() {
        return contentStart;
    }

    public int getContentEnd() {
        return contentEnd;
    }

    public Kind getKind() {
        return kind;
    }

    /** Whether the content is to be translated; if false, the whole span is to be protected. */
    public boolean isTranslatableContent() {
        return translatableContent;
    }

    /** Role name in lower case, for {@link Kind#ROLE}; null otherwise. */
    public String getRole() {
        return role;
    }

    /** Link target, URI, label, substitution name or footnote label; null when there is none. */
    public String getTarget() {
        return target;
    }

    /** The whole span in the given text. */
    public String text(String source) {
        return source.substring(start, end);
    }

    /** The part before the content in the given text. */
    public String prefix(String source) {
        return source.substring(start, contentStart);
    }

    /** The content in the given text. */
    public String content(String source) {
        return source.substring(contentStart, contentEnd);
    }

    /** The part after the content in the given text. */
    public String suffix(String source) {
        return source.substring(contentEnd, end);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MarkupSpan)) {
            return false;
        }
        MarkupSpan that = (MarkupSpan) o;
        return start == that.start
                && end == that.end
                && contentStart == that.contentStart
                && contentEnd == that.contentEnd
                && translatableContent == that.translatableContent
                && kind == that.kind
                && Objects.equals(role, that.role)
                && Objects.equals(target, that.target);
    }

    @Override
    public int hashCode() {
        return Objects.hash(start, end, contentStart, contentEnd, kind, translatableContent, role, target);
    }

    @Override
    public String toString() {
        return "MarkupSpan{" + kind + (role == null ? "" : "(" + role + ")") + " [" + start + "," + contentStart + ","
                + contentEnd + "," + end + ")" + (translatableContent ? " translatable" : " protected")
                + (target == null ? "" : " target=" + target) + "}";
    }
}
