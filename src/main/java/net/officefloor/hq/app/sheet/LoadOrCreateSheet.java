package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** Fetch the sheet by id, creating an empty one when it was never loaded before. */
public class LoadOrCreateSheet {

    public void load(@PathVariable("sheetId") String sheetId, SheetRepository repository, Out<Sheet> sheetOut) {
        String id = sheetId.trim();
        sheetOut.set(repository.findById(id).orElseGet(() -> repository.save(new Sheet(id, LocalDate.now()))));
    }
}
