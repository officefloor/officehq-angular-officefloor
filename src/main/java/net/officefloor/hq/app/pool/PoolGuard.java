package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;

/** The checks every pool change makes before anything else. */
final class PoolGuard {
    private PoolGuard() {
    }

    static void check(String sheet, String user, SheetStore sheets, SettingsStore settings)
            throws InvalidPoolException {
        if (user.isEmpty()) throw new InvalidPoolException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidPoolException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidPoolException(Role.ARCHIVED_REFUSED);
        if (sheets.today(sheet) == null) throw new InvalidPoolException("Load the sheet first.");
    }
}
