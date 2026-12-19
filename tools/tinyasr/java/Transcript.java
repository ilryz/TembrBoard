package local.pixelboard.asr;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** One push can return many events. Only the last partial is visible. */
final class Transcript {
    static final class Update {
        final String fixed, draft;
        Update(String fixed, String draft) { this.fixed = fixed; this.draft = draft; }
    }

    private boolean space;
    private String pendingPeriod = "";
    private String partial = "", previous = "";

    Transcript(boolean needSpace) { space = needSpace; }

    private static void words(StringBuilder out, JSONArray words, boolean afterWord)
            throws JSONException {
        for (int i = 0; i < words.length(); i++) {
            JSONObject w = words.getJSONObject(i);
            String s = w.getString("text");
            if (s.isEmpty()) continue;
            if ((afterWord || out.length() > 0) && !w.optBoolean("join", false)
                    && !Character.isWhitespace(s.charAt(0))) out.append(' ');
            out.append(s);
        }
    }

    // Keep an ordinary sentence stop only when more speech follows. A pause can
    // commit a sentence long before the microphone is stopped. Never backspace
    // over a committed character or inspect text outside this dictation.
    private static String withoutLastPeriod(String text) {
        int i = text.length();
        while (i > 0 && Character.isWhitespace(text.charAt(i - 1))) i--;
        if (i == 0 || ".。।۔។".indexOf(text.charAt(i - 1)) < 0 ||
                (i > 1 && text.charAt(i - 2) == text.charAt(i - 1)))
            return text;
        return text.substring(0, i - 1);
    }

    Update decode(String json, boolean finish) throws JSONException {
        JSONArray events = new JSONArray(json);
        StringBuilder committed = new StringBuilder();
        for (int i = 0; i < events.length(); i++) {
            JSONObject event = events.getJSONObject(i);
            switch (event.getString("type")) {
                case "commit":
                    words(committed, event.getJSONArray("words"), space);
                    partial = "";
                    break;
                case "partial":
                    StringBuilder next = new StringBuilder();
                    boolean left = space || committed.length() > 0;
                    words(next, event.getJSONArray("open"), left);
                    words(next, event.getJSONArray("tail"), left);
                    partial = next.toString();
                    break;
                case "language": case "eou": break;
                // tinypar is disabled. A session-wide rewrite must never reach the editor.
                default: throw new JSONException("Unsupported TinyASR event");
            }
        }
        if (finish && !partial.isEmpty()) {
            committed.append(partial);
            partial = "";
        }
        String fixed = "";
        if (committed.length() > 0) {
            String body = withoutLastPeriod(committed.toString());
            fixed = pendingPeriod + body;
            pendingPeriod = body.length() == committed.length() ? "" :
                    committed.substring(body.length(), body.length() + 1);
            space = true;
        }
        // A tentative next sentence can still be withdrawn, so the separator
        // stays in its composing region until that sentence is also committed.
        String draft = withoutLastPeriod(partial);
        if (!draft.isEmpty()) draft = pendingPeriod + draft;
        if (finish) pendingPeriod = "";
        if (fixed.isEmpty() && draft.equals(previous)) return null;
        previous = draft;
        return new Update(fixed, draft);
    }
}
