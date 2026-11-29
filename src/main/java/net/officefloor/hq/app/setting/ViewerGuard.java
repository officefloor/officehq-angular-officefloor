package net.officefloor.hq.app.setting;

import java.util.function.Function;

/** Refuses every change by a viewer: a viewer sees the whole sheet and can change nothing on it. */
public final class ViewerGuard {

    /** The refusal a viewer is shown for any change. */
    public static final String REFUSAL = "A viewer can change nothing on this sheet.";

    /** The refusal anyone is shown for any change on an archived sheet. */
    public static final String ARCHIVED = "This sheet is archived: nothing on it can change.";

    private ViewerGuard() {
    }

    /** Throws the step's own refusal when the user is a viewer on the sheet, or the sheet is archived; does nothing otherwise. */
    public static <E extends Exception> void refuse(SettingRepository settings, String sheetId, String user,
            Function<String, E> refusal) throws E {
        if (settings.isViewer(sheetId, user)) {
            throw refusal.apply(REFUSAL);
        }
        if (settings.isArchived(sheetId)) {
            throw refusal.apply(ARCHIVED);
        }
    }
}
