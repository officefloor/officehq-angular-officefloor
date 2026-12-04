package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/flag: a steward flags a person with a reason until a date
 * (blank: the sheet's today), replacing any flag they had; audit it and answer with the person. Refused,
 * writing nothing, for anyone but a steward.
 */
public class FlagPerson {
    public void flag(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val FlagFields fields, PersonStore store, SheetStore sheets, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can flag a person.");
        }
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        LocalDate until = fields.until() != null ? fields.until() : sheets.today(sheet);
        Person changed = store.flag(sheet, id, fields.reason(), until);
        if (changed == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        audit.record("PERSON_FLAGGED sheet=" + sheet + " by=" + by + " name=" + changed.name()
                + " reason=" + fields.reason() + " until=" + until);
        response.send(changed);
    }
}
