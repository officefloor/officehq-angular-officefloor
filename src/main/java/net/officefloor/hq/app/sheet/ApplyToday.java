package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Stores the sheet's new today (creating the sheet when never loaded) and publishes the sheet. */
public class ApplyToday {
    public void apply(@PathVariable("sheetId") String sheetId, @Val LocalDate today,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        Sheet before = repository.find(id);
        repository.ensure(id);
        repository.setToday(id, today);
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
