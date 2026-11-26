package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** Load a sheet by id, starting it empty when it was never loaded before. */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId, SheetStore store, Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        sheet.set(new SheetResponse(id, store.today(id).toString()));
    }
}
