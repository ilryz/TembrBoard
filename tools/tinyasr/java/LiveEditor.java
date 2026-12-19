package local.pixelboard.asr;

/** Main-thread state for a single field. Keep only the composing text and small anchors. */
final class LiveEditor {
    interface Port {
        Snapshot snapshot();
        boolean finish();
        void begin();
        void end();
        boolean selectDraft(int start, int end);
        boolean preview(String words);
        boolean commit(String words);
    }

    static final class Snapshot {
        final String text;
        final int offset, cursor;
        Snapshot(String text, int offset, int cursor) {
            this.text = text;
            this.offset = offset;
            this.cursor = cursor;
        }
    }

    private final Port port;
    private static final int ANCHOR = 20;
    private String left, right, draft = "";
    private int start;
    private boolean closed;
    final boolean needSpace;

    LiveEditor(Port port) {
        this.port = port;
        Snapshot s = port.snapshot();
        if (s == null || !port.finish()) throw new IllegalStateException("No caret");
        s = port.snapshot();
        if (s == null) throw new IllegalStateException("No caret");
        start = s.offset + s.cursor;
        left = s.text.substring(Math.max(0, s.cursor - ANCHOR), s.cursor);
        right = s.text.substring(s.cursor, Math.min(s.text.length(), s.cursor + ANCHOR));
        needSpace = !left.isEmpty() && !Character.isWhitespace(left.charAt(left.length() - 1))
                && "([«“{/-".indexOf(left.charAt(left.length() - 1)) < 0;
    }

    private boolean sameDraft(Snapshot s) {
        if (s == null || s.offset + s.cursor != start + draft.length()) return false;
        int from = s.cursor - draft.length();
        return s.text.startsWith(draft, from) && s.text.startsWith(left, from - left.length())
                && s.text.startsWith(right, s.cursor);
    }

    boolean render(Transcript.Update update) {
        if (closed) return false;
        if (update == null) return true;
        port.begin();
        try {
            if (!sameDraft(port.snapshot())) return fail();
            // Re-establish the range even if the host dropped its composing span.
            if (!draft.isEmpty() && !port.selectDraft(start, start + draft.length())) return fail();
            if (!update.fixed.isEmpty()) {
                if (!port.commit(update.fixed)) return fail();
                start += update.fixed.length();
                left = left + update.fixed;
                left = left.substring(Math.max(0, left.length() - ANCHOR));
                draft = "";
            }
            if (!update.draft.isEmpty()) {
                if (!port.preview(update.draft)) return fail();
            } else if (!draft.isEmpty() && !port.commit("")) return fail();
            draft = update.draft;
            return true;
        } finally {
            port.end();
        }
    }

    private boolean fail() {
        closed = true;
        return false;
    }

    void close() {
        if (!closed && !draft.isEmpty() && sameDraft(port.snapshot())) port.finish();
        closed = true;
    }
}
