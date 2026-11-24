package net.officefloor.hq.app.statement;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/statements: the statement summary of each person who has one. */
public class ListStatements {
    public void list(@PathVariable("sheetId") String sheetId,
            @org.springframework.web.bind.annotation.RequestParam(value = "asOf", required = false) String asOf,
            net.officefloor.hq.app.statement.SheetHistory history, StatementStore store,
            ObjectResponse<List<StatementSummary>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        java.time.LocalDate on = net.officefloor.hq.app.statement.SheetHistory.asOfParam(asOf);
        response.send(on != null ? history.view(sheet, on).statements() : store.list(sheet));
    }
}
