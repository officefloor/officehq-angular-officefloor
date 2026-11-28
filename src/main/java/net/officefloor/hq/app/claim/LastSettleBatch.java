package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The number of the sheet's last settle batch (null: none). */
public class LastSettleBatch {
    public void last(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history, ClaimRepository claims,
            ObjectResponse<SettleBatchResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> new SettleBatchResponse(claims.lastBatch(id)),
                jdbc -> new SettleBatchResponse(new ClaimRepository(jdbc).lastBatch(id))));
    }
}
