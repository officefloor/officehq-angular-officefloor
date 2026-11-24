package net.officefloor.hq.app.statement;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/statements: the statement summary of each person who has one. */
public class ListStatements {
    public void list(@PathVariable("sheetId") String sheetId, StatementStore store,
            ObjectResponse<List<StatementSummary>> response) {
        response.send(store.list(sheetId == null ? "" : sheetId.trim()));
    }
}
