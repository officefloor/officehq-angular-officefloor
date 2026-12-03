package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** POST /api/sheets/{sheetId}/people: add a person and answer with them. */
public class CreatePerson {
    public void create(@PathVariable("sheetId") String sheetId, @Val PersonFields fields, PersonStore store,
            ObjectResponse<Person> response) throws InvalidSheetRequestException {
        response.send(store.add(SheetIds.check(sheetId), fields));
    }
}
