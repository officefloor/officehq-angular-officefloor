package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Retire a person from a date (the sheet's today when none is given). Their claims keep counting. */
public class RetirePerson {
    public void retire(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidRetire request, SheetRepository sheets, PersonRepository people, Audit audit,
            Out<PersonResponse> person) throws SheetNotFoundException, PersonNotFoundException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        LocalDate from = request.date() == null ? today : request.date();
        if (!people.retire(id, pid, from)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse retired = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        audit.change("PERSON_RETIRED", id, request.user(), "name=" + retired.name(), "from=" + from);
        person.set(retired);
    }
}
