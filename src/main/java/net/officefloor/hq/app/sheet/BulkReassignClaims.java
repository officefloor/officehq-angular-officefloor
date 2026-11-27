package net.officefloor.hq.app.sheet;

import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Move the selected claims to one person together. They are taken in list order (people in the order they were
 * added, each person's claims newest first, as listed before the move). Each one is moved as a single move would
 * be, with its own CLAIM_REASSIGNED and rollup lines; one that cannot be moved (or is not on the sheet) is
 * refused and left as it is. Responds with the sheet and how many were moved and refused.
 */
public class BulkReassignClaims {
    public void reassign(@PathVariable("sheetId") String sheetId, @RequestBody BulkReassignRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<BulkReassignResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        if (request == null || request.personId() == null) {
            throw new InvalidSheetException("Choose the person to move the claims to.");
        }
        long to = request.personId();
        Set<Long> selected = new HashSet<>();
        if (request.claimIds() != null) {
            for (Long cid : request.claimIds()) {
                if (cid != null) {
                    selected.add(cid);
                }
            }
        }
        if (Viewers.is(id, user, store) || Archives.is(id, store)) {
            response.send(new BulkReassignResponse(SheetResponse.of(id, store), 0, selected.size()));
            return;
        }
        store.ensure(id);
        int moved = 0;
        for (PersonResponse p : SheetResponse.of(id, store).people()) {
            for (ClaimResponse c : p.claims()) {
                if (!selected.contains(c.id())) {
                    continue;
                }
                Rollup before = Rollup.of(id, store);
                try {
                    ReassignClaim.move(id, c.id(), to, user, store, audit, true);
                } catch (InvalidSheetException refused) {
                    continue;
                }
                moved++;
                Rollup.record(before, id, user, store, audit);
            }
        }
        response.send(new BulkReassignResponse(SheetResponse.of(id, store), moved, selected.size() - moved));
    }
}
