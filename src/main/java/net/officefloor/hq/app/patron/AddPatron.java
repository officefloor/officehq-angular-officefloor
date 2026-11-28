package net.officefloor.hq.app.patron;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Name another person on the sheet as a person's patron: not themselves, and not one they already have.
 * A refusal writes nothing.
 */
public class AddPatron {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PatronRequest request, SheetRepository sheets, PersonRepository people,
            PatronRepository patrons, Audit audit, net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<PatronResponse> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        if (request.patronId() == null) throw new InvalidSheetException("Choose a patron.");
        PersonResponse patron = people.find(id, request.patronId());
        if (patron == null) throw new InvalidSheetException("No such patron on this sheet.");
        if (patron.id() == person.id()) throw new InvalidSheetException("A person cannot be their own patron.");
        if (patrons.exists(id, pid, patron.id()))
            throw new InvalidSheetException(patron.name() + " is already a patron of " + person.name() + ".");
        patrons.add(id, pid, patron.id());
        audit.record("PATRON_ADDED sheet=" + id + " by=" + by + " name=" + person.name() + " patron="
                + patron.name());
        response.send(new PatronResponse(pid, patron.id()));
    }
}
