package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the grade's rate from its from-date on the sheet, replacing one already there; the stored rate goes on. */
public class SaveRate {
    public Rate save(@Val ValidRate request, @Val Sheet sheet, RateRepository repository) {
        return repository.set(sheet.id(), request.grade(), request.basisPoints(), request.from(), request.to());
    }
}
