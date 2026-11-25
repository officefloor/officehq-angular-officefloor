package net.officefloor.hq.app.claim;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** GET /api/sheets/{sheetId}/settle-batch: the number of the sheet's last settle batch (null when none),
 *  kept on the sheet even when the claims it settled have left it. Viewed as of a date it is null: the
 *  screen then goes by the batches of the claims as they stood that day. */
public class ShowSettleBatch {
    public void show(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asOf", required = false) String asOf, ClaimStore store,
            ObjectResponse<SettleBatch> response) {
        if (net.officefloor.hq.app.statement.SheetHistory.asOfParam(asOf) != null) {
            response.send(new SettleBatch(null));
            return;
        }
        response.send(new SettleBatch(store.lastBatch(sheetId == null ? "" : sheetId.trim())));
    }
}
