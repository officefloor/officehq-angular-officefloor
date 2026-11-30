package net.officefloor.hq.app.sheet;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet as the store holds it, in a list of one; an empty list when it was never loaded. Never creates it. */
public class LookupSheet {
    public void lookup(@PathVariable("sheetId") String sheetId, SheetRepository sheets,
            ObjectResponse<List<SheetResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        response.send(!id.isEmpty() && sheets.exists(id) ? List.of(SheetResponse.of(id, sheets)) : List.of());
    }
}
