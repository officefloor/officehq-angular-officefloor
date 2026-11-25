package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;

/** The checks every crew change makes before anything else. */
final class CrewGuard {
    private CrewGuard() {
    }

    static void check(String sheet, String user, SheetStore sheets, SettingsStore settings)
            throws InvalidCrewException {
        if (user.isEmpty()) throw new InvalidCrewException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidCrewException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidCrewException(Role.ARCHIVED_REFUSED);
        if (sheets.today(sheet) == null) throw new InvalidCrewException("Load the sheet first.");
    }
}
