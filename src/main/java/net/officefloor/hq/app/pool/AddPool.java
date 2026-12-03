package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/pools: add a pool, audit it and answer with it. */
public class AddPool {
    public void add(@PathVariable("sheetId") String sheetId, @Val PoolRequest request, PoolStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Pool> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Pool added = store.add(sheet, request.name());
        audit.record("POOL_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name=" + added.name());
        response.send(added);
    }
}
