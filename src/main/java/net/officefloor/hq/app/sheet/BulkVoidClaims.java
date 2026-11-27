package net.officefloor.hq.app.sheet;

import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Void the selected claims together with one reason. They are taken in list order (people in their list
 * positions, each person's claims newest first). Each one is voided as a single void would be, with its own
 * CLAIM_VOIDED and rollup lines; one that cannot be voided (or is not on the sheet) is refused and left as it
 * is. Responds with the sheet and how many were voided and refused.
 */
public class BulkVoidClaims {
    public void voidClaims(@PathVariable("sheetId") String sheetId, @RequestBody BulkVoidRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<BulkVoidResponse> response) throws InvalidSheetException {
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
            response.send(new BulkVoidResponse(SheetResponse.of(id, store), 0, selected.size()));
            return;
        }
        store.ensure(id);
        String reason = request == null || request.reason() == null ? "" : request.reason();
        int voided = 0;
        for (PersonResponse p : SheetResponse.of(id, store).people()) {
            for (ClaimResponse c : p.claims()) {
                if (!selected.contains(c.id())) {
                    continue;
                }
                Rollup before = Rollup.of(id, store);
                try {
                    ApplyClaimStatus.voidClaim(id, c.id(), reason, user, store, audit);
                } catch (InvalidSheetException refused) {
                    continue;
                }
                voided++;
                Rollup.record(before, id, user, store, audit);
            }
        }
        response.send(new BulkVoidResponse(SheetResponse.of(id, store), voided, selected.size() - voided));
    }
}
