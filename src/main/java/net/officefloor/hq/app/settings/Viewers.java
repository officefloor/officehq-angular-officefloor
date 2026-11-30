package net.officefloor.hq.app.settings;

/** Guards every change to a sheet: a user whose role is viewer is refused before anything is written. */
public final class Viewers {
    private Viewers() {
    }

    /** Refuse the change when the user is a viewer on the sheet. */
    public static void refuse(SettingsRepository settings, String sheetId, String user) throws ViewerRefusedException {
        String id = sheetId == null ? "" : sheetId.trim();
        String name = user == null ? "" : user.trim();
        if (SettingsRepository.VIEWER.equals(settings.roleOf(id, name))) {
            throw new ViewerRefusedException();
        }
    }
}
