package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Save an edited person. A refused save writes nothing. */
public class SavePerson {
    public void save(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody PersonRequest request, PersonRepository people, Audit audit,
            ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        String name = PersonFields.name(request);
        String grade = PersonFields.grade(request);
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonFields.unique(people, id, name, pid);
        if (!people.update(id, pid, name, grade)) throw new InvalidSheetException("No such person.");
        audit.record("PERSON_EDITED sheet=" + id + " by=" + by + " person=" + pid + " grade=" + grade
                + " name=" + name);
        response.send(new PersonResponse(pid, name, grade));
    }
}
