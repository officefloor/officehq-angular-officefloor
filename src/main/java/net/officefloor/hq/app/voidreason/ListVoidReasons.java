package net.officefloor.hq.app.voidreason;

import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's void reasons (as they stood at the end of the as-of date, when given). */
public class ListVoidReasons {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            VoidReasonRepository reasons, ObjectResponse<VoidReasonsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> new VoidReasonsResponse(reasons.list(id)),
                jdbc -> new VoidReasonsResponse(new VoidReasonRepository(jdbc).list(id))));
    }
}
