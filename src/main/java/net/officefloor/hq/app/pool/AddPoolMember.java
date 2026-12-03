package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/pool-members: add a person to a pool, audit it and answer with the member. */
public class AddPoolMember {
    public void add(@PathVariable("sheetId") String sheetId, @Val PoolMemberRequest request, PoolStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<PoolMember> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        PoolMember added = store.addMember(sheet, request.pool(), request.personId(), new BigDecimal(request.share()));
        audit.record("POOL_MEMBER_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " pool="
                + request.pool() + " name=" + added.name() + " share=" + added.share());
        response.send(added);
    }
}
