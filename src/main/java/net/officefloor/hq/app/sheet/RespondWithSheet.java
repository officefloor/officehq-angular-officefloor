package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Respond with the sheet as the store holds it now, its people in the order they were added. */
public class RespondWithSheet {

    public void respond(@Val Sheet sheet, PersonRepository people, ObjectResponse<SheetResponse> response) {
        response.send(SheetResponse.from(sheet, people.findBySheetIdOrderByIdAsc(sheet.getId())));
    }
}
