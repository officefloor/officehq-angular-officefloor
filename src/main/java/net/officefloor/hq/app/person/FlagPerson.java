package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A steward flags a person with a reason until a date (inclusive), replacing any flag before. While the
 * sheet's today is on or before the until-date the row shows the reason and only a steward may open a
 * claim of the person; after it the flag shows nothing and has no effect. Anyone but a steward, or a
 * blank reason, is refused, writing nothing.
 */
public class FlagPerson {
    public void flag(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody FlagRequest request, SheetRepository sheets, PersonRepository people,
            SettingRepository settings, Audit audit, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can flag a person.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) throw new InvalidSheetException("Enter a reason for the flag.");
        if (reason.length() > 500) throw new InvalidSheetException("The reason is too long.");
        String raw = request.until() == null ? "" : request.until().trim();
        if (raw.isEmpty()) throw new InvalidSheetException("Enter the flag's until-date.");
        if (!raw.matches("\\d{4}-\\d{2}-\\d{2}")) throw new InvalidSheetException("Enter the date as yyyy-mm-dd.");
        LocalDate until;
        try {
            until = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter a real date.");
        }
        people.flag(id, pid, reason, until);
        audit.record("PERSON_FLAGGED sheet=" + id + " by=" + by + " name=" + person.name() + " reason=" + reason
                + " until=" + until);
        response.send(people.find(id, pid));
    }
}
