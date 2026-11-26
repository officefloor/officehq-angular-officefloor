package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** Load a sheet by id, starting it empty when it was never loaded before. */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId, SheetStore store, Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || id.length() > 200) {
            throw new InvalidSheetException("A sheet id must be 1 to 200 characters.");
        }
        store.ensure(id);
        sheet.set(new SheetResponse(id));
    }
}
