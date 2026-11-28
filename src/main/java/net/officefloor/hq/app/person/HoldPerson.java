package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add a hold on a person from a date (the sheet's today when blank) to an optional date (open-ended
 * when blank). Their OPEN claims dated within it, unless bound by a statement, count in no live total.
 * A hold ends on its to-date; there is no release. A refused hold writes nothing.
 */
public class HoldPerson {
    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody HoldRequest request, SheetRepository sheets, PersonRepository people, Rollup rollup,
            Audit audit, net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        LocalDate from = date(request == null ? null : request.from());
        if (from == null) from = today;
        LocalDate to = date(request == null ? null : request.to());
        if (to != null && to.isBefore(from))
            throw new InvalidSheetException("The hold's to-date cannot be before its from-date.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        people.hold(id, pid, from, to);
        audit.record("PERSON_HELD sheet=" + id + " by=" + by + " name=" + person.name() + " from=" + from);
        rollup.report(id, by, figuresBefore);
        response.send(people.find(id, pid));
    }

    /** A typed date, or null when blank. */
    private static LocalDate date(String value) throws InvalidSheetException {
        String raw = value == null ? "" : value.trim();
        if (raw.isEmpty()) return null;
        if (!raw.matches("\\d{4}-\\d{2}-\\d{2}")) throw new InvalidSheetException("Enter the date as yyyy-mm-dd.");
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter a real date.");
        }
    }
}
