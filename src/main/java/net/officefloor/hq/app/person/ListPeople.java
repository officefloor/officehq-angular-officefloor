package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/people: the sheet's people in the order they were added. */
public class ListPeople {
    public void list(@PathVariable("sheetId") String sheetId, PersonStore store,
            ObjectResponse<List<Person>> response) {
        response.send(store.list(sheetId == null ? "" : sheetId.trim()));
    }
}
