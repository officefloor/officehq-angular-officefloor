package net.officefloor.hq.app.settings;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/void-reasons: the sheet's void reasons, in the order added, with their counts. */
public class ListVoidReasons {
    public void list(@PathVariable("sheetId") String sheetId, VoidReasonStore store,
            ObjectResponse<List<VoidReason>> response) {
        response.send(store.list(sheetId == null ? "" : sheetId.trim()));
    }
}
