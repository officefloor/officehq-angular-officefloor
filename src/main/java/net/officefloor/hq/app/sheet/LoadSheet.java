package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** Loads (creating when new) the sheet named by the path. */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        sheet.set(repository.find(id));
    }
}
