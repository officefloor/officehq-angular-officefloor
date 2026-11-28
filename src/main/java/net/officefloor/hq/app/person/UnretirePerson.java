package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Unretire a retired person on the sheet's today: they are no longer retired, and the retirement is
 * kept as a past one from its date to today (claims dated after the from and before the to stay
 * refused). Anyone not retired is refused. Audits PERSON_UNRETIRED and the figures it moves. A refused
 * unretire writes nothing.
 */
public class UnretirePerson {
    public void unretire(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody(required = false) UnretireRequest request, SheetRepository sheets, PersonRepository people,
            Audit audit, Rollup rollup, SettingRepository settings, ObjectResponse<PersonResponse> response)
            throws InvalidSheetException {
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
        if (person.retiredFrom() == null) throw new InvalidSheetException(person.name() + " is not retired.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        people.unretire(id, pid, LocalDate.parse(person.retiredFrom()), today);
        audit.record("PERSON_UNRETIRED sheet=" + id + " by=" + by + " name=" + person.name() + " on=" + today);
        rollup.report(id, by, figuresBefore);
        response.send(people.find(id, pid));
    }
}
