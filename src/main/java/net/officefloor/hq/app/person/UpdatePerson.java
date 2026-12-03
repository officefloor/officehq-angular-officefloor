package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** PUT /api/sheets/{sheetId}/people/{personId}: change a person and answer with them. */
public class UpdatePerson {
    public void update(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PersonFields fields, PersonStore store, ObjectResponse<Person> response)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id;
        try {
            id = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException("No such person on this sheet.");
        }
        Person updated = store.update(sheet, id, fields);
        if (updated == null) {
            throw new InvalidSheetRequestException("No such person on this sheet.");
        }
        response.send(updated);
    }
}
