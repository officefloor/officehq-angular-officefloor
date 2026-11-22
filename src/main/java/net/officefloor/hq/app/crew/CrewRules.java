package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;

/** The checks every crew change shares. */
final class CrewRules {

    private CrewRules() {
    }

    /** The sheet's id, once the sheet exists and the user may change it. */
    static String sheet(String sheetId, String user, SettingsRepository settings, SheetRepository sheets) throws InvalidCrewException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidCrewException("Load the sheet first");
        }
        if (user == null || user.isBlank()) {
            throw new InvalidCrewException("Sign in first");
        }
        if (settings.isViewer(id, user)) {
            throw new InvalidCrewException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidCrewException(SettingsRepository.ARCHIVED_REFUSED);
        }
        return id;
    }

    /** The person id the request names, once it is a person of the sheet. */
    static long person(String sheetId, String raw, CrewRepository crews) throws InvalidCrewException {
        long personId;
        try {
            personId = Long.parseLong(raw == null ? "" : raw.trim());
        } catch (NumberFormatException e) {
            throw new InvalidCrewException("Choose a person");
        }
        if (crews.personName(sheetId, personId).isEmpty()) {
            throw new InvalidCrewException("Choose a person on the sheet");
        }
        return personId;
    }
}
