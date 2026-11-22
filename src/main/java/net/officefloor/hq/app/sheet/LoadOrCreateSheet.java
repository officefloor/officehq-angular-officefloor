package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Load the sheet by id; a sheet never loaded before starts empty. */
public class LoadOrCreateSheet {
    public void load(@Val SheetId id, @Val SheetLoadRequest request, SheetRepository repository,
            Out<Sheet> sheetOut) {
        repository.createIfAbsent(id.value(), request.user());
        sheetOut.set(repository.find(id.value()).orElseThrow());
    }
}
