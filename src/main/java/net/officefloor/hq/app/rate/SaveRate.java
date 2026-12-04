package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Stores the grade's rate on the sheet; the stored rate goes to the next step. */
public class SaveRate {
    public Rate save(@Val ValidRate request, @Val Sheet sheet, RateRepository repository) {
        return repository.set(sheet.id(), request.grade(), request.basisPoints());
    }
}
