package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** PUT /api/sheets/{sheetId}/today: store the sheet's new today and answer with the sheet. */
public class SaveToday {
    public void save(@PathVariable("sheetId") String sheetId, @Val LocalDate today, SheetStore store,
            ObjectResponse<SheetResponse> response) throws InvalidSheetRequestException {
        String id = SheetIds.check(sheetId);
        store.setToday(id, today);
        response.send(new SheetResponse(id, store.today(id).toString()));
    }
}
