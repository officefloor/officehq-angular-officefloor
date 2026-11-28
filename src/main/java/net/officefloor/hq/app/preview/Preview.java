package net.officefloor.hq.app.preview;

import java.time.LocalDate;

/**
 * A signed-in user's preview date: while it is set, every read (a GET carrying the {@code preview}
 * request parameter, see {@link PreviewFilter}) is answered as if the sheet's today were that date,
 * over the sheet's current records. Changes never carry it, so every change uses the sheet's real today.
 */
public final class Preview {
    /** The request parameter carrying the preview date (yyyy-mm-dd). */
    public static final String PARAM = "preview";

    private static final ThreadLocal<LocalDate> CURRENT = new ThreadLocal<>();

    private Preview() {
    }

    /** The preview date of the read being answered, or null when none. */
    public static LocalDate current() {
        return CURRENT.get();
    }

    /** The today a read uses: the preview date while one is set, else the sheet's stored today (null: no sheet). */
    public static LocalDate apply(LocalDate stored) {
        LocalDate preview = CURRENT.get();
        return stored == null || preview == null ? stored : preview;
    }

    static void set(LocalDate date) {
        if (date == null) CURRENT.remove();
        else CURRENT.set(date);
    }
}
