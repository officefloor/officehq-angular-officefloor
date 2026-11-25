package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** Loads (creating when new) the sheet named by the path. */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || id.length() > 200) {
            throw new InvalidSheetIdException("A sheet id must be 1 to 200 characters");
        }
        repository.ensure(id);
        sheet.set(new Sheet(id));
    }
}
