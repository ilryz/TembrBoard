package local.pixelboard.asr;

import android.os.Build;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.SurroundingText;

final class AndroidEditor implements LiveEditor.Port {
    private final InputConnection ic;
    AndroidEditor(InputConnection ic) { this.ic = ic; }

    @Override public LiveEditor.Snapshot snapshot() {
        if (Build.VERSION.SDK_INT >= 31) {
            SurroundingText s = ic.getSurroundingText(4096, 24, 0);
            if (s != null && s.getOffset() >= 0) {
                if (s.getSelectionStart() != s.getSelectionEnd() || s.getSelectionStart() < 0
                        || s.getSelectionStart() > s.getText().length()) return null;
                return new LiveEditor.Snapshot(s.getText().toString(), s.getOffset(), s.getSelectionStart());
            }
        }
        ExtractedTextRequest r = new ExtractedTextRequest();
        r.hintMaxChars = 8192;
        ExtractedText t = ic.getExtractedText(r, 0);
        if (t == null || t.text == null || t.startOffset < 0 || t.partialEndOffset > 0
                || t.selectionStart != t.selectionEnd || t.selectionStart < 0
                || t.selectionStart > t.text.length()) return null;
        return new LiveEditor.Snapshot(t.text.toString(), t.startOffset, t.selectionStart);
    }
    @Override public boolean finish() { return ic.finishComposingText(); }
    @Override public void begin() { ic.beginBatchEdit(); }
    @Override public void end() { ic.endBatchEdit(); }
    @Override public boolean selectDraft(int from, int to) { return ic.setComposingRegion(from, to); }
    @Override public boolean preview(String value) { return ic.setComposingText(value, 1); }
    @Override public boolean commit(String value) { return ic.commitText(value, 1); }
}
