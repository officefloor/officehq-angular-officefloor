package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/people: the sheet's people in the order they were added. */
public class ListPeople {
    public void list(@PathVariable("sheetId") String sheetId, PersonStore store,
            ObjectResponse<List<Person>> response) throws InvalidSheetRequestException {
        response.send(store.list(SheetIds.check(sheetId)));
    }
}
