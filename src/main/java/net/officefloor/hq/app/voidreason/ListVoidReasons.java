package net.officefloor.hq.app.voidreason;

import java.util.List;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** GET /api/sheets/{sheetId}/void-reasons: the sheet's void reasons in the order added, each with its VOID count. */
public class ListVoidReasons {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf,
            @RequestHeader(name = AsOfHistory.PREVIEW_HEADER, required = false) String preview, AsOfHistory history,
            VoidReasonStore store, ObjectResponse<List<VoidReason>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(history.read(sheet, asOf, preview, () -> store.list(sheet)));
    }
}
