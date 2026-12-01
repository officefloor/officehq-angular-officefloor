package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Flag a person with a reason until a date (the sheet's today when none is given), replacing any flag they had.
 * While the sheet's today is on or before the until-date, only a steward may open a claim of theirs.
 */
public class FlagPerson {
    public void flag(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidFlag request, SheetRepository sheets, PersonRepository people, Audit audit,
            Out<PersonResponse> person) throws SheetNotFoundException, PersonNotFoundException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse current = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        LocalDate until = request.until() == null ? today : request.until();
        people.flag(id, pid, request.reason(), until);
        audit.change("PERSON_FLAGGED", id, request.user(), "name=" + current.name(), "reason=" + request.reason(),
                "until=" + until);
        person.set(people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId)));
    }
}
