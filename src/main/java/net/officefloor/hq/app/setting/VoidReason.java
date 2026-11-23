package net.officefloor.hq.app.setting;

/** A void reason being added to the sheet's list: its text, trimmed with inner spaces collapsed. */
public record VoidReason(String reason) {

    /** {@code text} as a reason is held: trimmed, inner runs of white space made single spaces ("" when null). */
    public static String normalise(String text) {
        return text == null ? "" : text.trim().replaceAll("\\s+", " ");
    }
}
