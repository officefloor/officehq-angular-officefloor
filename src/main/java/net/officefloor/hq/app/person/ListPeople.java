package net.officefloor.hq.app.person;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/people: the sheet's people in the order they were added. */
public class ListPeople {
    public void list(@PathVariable("sheetId") String sheetId,
            @org.springframework.web.bind.annotation.RequestParam(value = "asOf", required = false) String asOf,
            net.officefloor.hq.app.statement.SheetHistory history, PersonStore store,
            ObjectResponse<List<Person>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        java.time.LocalDate on = net.officefloor.hq.app.statement.SheetHistory.asOfParam(asOf);
        response.send(on != null ? history.view(sheet, on).people() : store.list(sheet));
    }
}
