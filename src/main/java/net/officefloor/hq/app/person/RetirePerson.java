package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Retire a person from a date (the sheet's today when blank). From the day the date is reached (the
 * sheet's today on or after it) their OPEN and PENDING claims unbound by a statement leave the live
 * totals, as a hold's would; claims dated after the date are refused from then on. Audits the figures it moves. A refused retire writes nothing.
 */
public class RetirePerson {
    public void retire(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody RetireRequest request, SheetRepository sheets, PersonRepository people, Audit audit, net.officefloor.hq.app.Rollup rollup,
            net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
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
        LocalDate from = date(request, today);
        net.officefloor.hq.app.Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        people.retire(id, pid, from);
        audit.record("PERSON_RETIRED sheet=" + id + " by=" + by + " name=" + person.name() + " from=" + from);
        rollup.report(id, by, figuresBefore);
        response.send(people.find(id, pid));
    }

    private static LocalDate date(RetireRequest request, LocalDate today) throws InvalidSheetException {
        String raw = request == null || request.from() == null ? "" : request.from().trim();
        if (raw.isEmpty()) return today;
        if (!raw.matches("\\d{4}-\\d{2}-\\d{2}")) throw new InvalidSheetException("Enter the date as yyyy-mm-dd.");
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter a real date.");
        }
    }
}
