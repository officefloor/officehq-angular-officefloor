package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's people, in the order they were added. */
public class ListPeople {
    public void list(@PathVariable("sheetId") String sheetId, PersonRepository people,
            ObjectResponse<List<PersonResponse>> response) throws InvalidSheetException {
        response.send(people.list(SheetIds.id(sheetId)));
    }
}
