package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds the validated pool to the sheet (creating the sheet when never loaded) and publishes the sheet; refused when
 * the sheet already has a pool or a crew of that name. The sheet's row is locked first so two users cannot both add it.
 */
public class ApplyPool {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidPool pool,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidPoolException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        if (repository.poolId(id, pool.name()) != null) {
            throw new InvalidPoolException(pool.name() + " is already a pool");
        }
        if (repository.crewId(id, pool.name()) != null) {
            throw new InvalidPoolException(pool.name() + " is already a crew");
        }
        repository.addPool(id, pool.name());
        audit.poolAdded(id, user, pool.name());
        sheet.set(repository.find(id));
    }
}
