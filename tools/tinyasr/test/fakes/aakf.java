import java.util.Locale;

/** Test-only in-process layout source, never included by build-local.sh. */
public final class aakf {
    public static Locale active;
    public static Layout l() { return active == null ? null : new Layout(); }
    public static final class Layout { public Tag i() { return new Tag(); } }
    public static final class Tag { public Locale t() { return active; } }
}
