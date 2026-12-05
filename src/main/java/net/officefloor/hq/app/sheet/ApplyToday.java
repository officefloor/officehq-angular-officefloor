package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Val;

/** Stores the sheet's new today; the sheet as it now is goes to the next step. */
public class ApplyToday {
    public Sheet apply(@Val LocalDate today, @Val Sheet sheet, SheetRepository repository) {
        repository.setToday(sheet.id(), today);
        return new Sheet(sheet.id(), today, sheet.archived());
    }
}
