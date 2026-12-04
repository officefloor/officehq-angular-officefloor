package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** Loads the sheet by id, starting an empty one when it was never loaded before. */
public class LoadSheet {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestHeader(value = "X-User", required = false) String user,
            SheetRepository repository, Out<Sheet> sheet) {
        sheet.set(repository.loadOrCreate(sheetId.trim(), user == null ? "" : user.trim()));
    }
}
