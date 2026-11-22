package net.officefloor.hq.app.pool;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's pools, after the member just added. */
public class RespondWithPoolsAfterMember {
    public void respond(@Val PoolMemberChange change, PoolRepository pools, SheetRepository sheets,
            ObjectResponse<List<PoolResponse>> response) {
        String sid = change.sheetId();
        LocalDate today = sheets.find(sid).map(Sheet::today).orElse(null);
        response.send(pools.list(sid).stream().map(p -> PoolResponse.from(p, today)).toList());
    }
}
