package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Add the pool to the sheet; a name the sheet already has is refused. */
public class ApplyPool {

    public void apply(@Val NewPool pool, @Val Sheet sheet, SheetRepository sheets) throws InvalidPoolException {
        if (sheet.crew(pool.name()) != null) {
            throw new InvalidPoolException("There is already a crew named \"" + pool.name() + "\".");
        }
        if (!sheet.addPool(pool.name())) {
            throw new InvalidPoolException("There is already a pool named \"" + pool.name() + "\".");
        }
        sheets.saveAndFlush(sheet); // one added at once by another user fails here, before anything is audited
    }
}
