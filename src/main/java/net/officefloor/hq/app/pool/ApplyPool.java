package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplyPool {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidPool request, SheetRepository sheets,
            PoolRepository pools, Audit audit, Out<PoolsResponse> out) throws SheetNotFoundException, InvalidPoolException {
        String id = sheetId.trim();
        sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        if (pools.isCrew(id, request.name())) {
            throw new InvalidPoolException("The sheet already has a crew named " + request.name() + ".");
        }
        if (!pools.add(id, request.name())) {
            throw new InvalidPoolException("The sheet already has a pool named " + request.name() + ".");
        }
        audit.change("POOL_ADDED", id, request.user(), "name=" + request.name());
        out.set(new PoolsResponse(pools.list(id)));
    }
}
