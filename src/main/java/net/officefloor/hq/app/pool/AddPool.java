package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/pools: add a pool by name (trimmed); a blank name, a crew's name, or one already used on
 *  the sheet is refused. Writes POOL_ADDED; returns the sheet's pools. */
public class AddPool {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PoolRequest request, SheetStore sheets,
            SettingsStore settings, PoolStore store, PoolCuts cuts, Audit audit, ObjectResponse<List<Pool>> response)
            throws InvalidPoolException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        PoolGuard.check(sheet, user, sheets, settings);
        if (name.isEmpty()) throw new InvalidPoolException("Enter a pool name.");
        if (name.length() > 200) throw new InvalidPoolException("A pool name is at most 200 characters.");
        if (!store.add(sheet, name, user)) throw new InvalidPoolException(name + " is already a pool.");
        audit.change("POOL_ADDED", sheet, user, "name=" + name);
        response.send(cuts.list(sheet));
    }
}
