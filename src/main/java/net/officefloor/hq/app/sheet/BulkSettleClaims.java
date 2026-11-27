package net.officefloor.hq.app.sheet;

import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Open the selected claims together. They are taken in list order (people in the order they were added, each
 * person's claims newest first), so they are numbered in that order. Each one is settled as a single open would
 * be, with its own audit lines; one that cannot be settled (or is not on the sheet) is refused and left as it
 * is. Responds with the sheet and how many were settled and refused.
 */
public class BulkSettleClaims {
    public void settle(@PathVariable("sheetId") String sheetId, @RequestBody BulkSettleRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<BulkSettleResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Set<Long> selected = new HashSet<>();
        if (request != null && request.claimIds() != null) {
            for (Long cid : request.claimIds()) {
                if (cid != null) {
                    selected.add(cid);
                }
            }
        }
        if (Viewers.is(id, user, store) || Archives.is(id, store)) {
            response.send(new BulkSettleResponse(SheetResponse.of(id, store), 0, selected.size()));
            return;
        }
        store.ensure(id);
        int settled = 0;
        for (PersonResponse p : SheetResponse.of(id, store).people()) {
            for (ClaimResponse c : p.claims()) {
                if (!selected.contains(c.id())) {
                    continue;
                }
                Rollup before = Rollup.of(id, store);
                try {
                    ApplyClaimStatus.settle(id, c.id(), user, store, audit);
                } catch (InvalidSheetException refused) {
                    continue;
                }
                settled++;
                Rollup.record(before, id, user, store, audit);
            }
        }
        response.send(new BulkSettleResponse(SheetResponse.of(id, store), settled, selected.size() - settled));
    }
}
