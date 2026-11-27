package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Settle the selected claims together, all or nothing. They are taken in list order (people in the order they
 * were added, each person's claims newest first), so they are numbered in that order. If any selected claim
 * cannot be settled by the user (any refusal a single settle would give, or not on the sheet; going to PENDING
 * is not a refusal), none is settled, every one counts as refused and nothing is written. Otherwise each is
 * settled as a single settle would be, with its own audit lines; the bulk settle is the sheet's next batch, each
 * claim keeps the batch number, and BATCH_SETTLED batch=<n> count=<claims> total=<frozen figures of those
 * SETTLED> is written after them. Responds with the sheet and how many were settled and refused.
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
        List<Long> ordered = new ArrayList<>();
        for (PersonResponse p : SheetResponse.of(id, store).people()) {
            for (ClaimResponse c : p.claims()) {
                if (selected.contains(c.id())) {
                    ordered.add(c.id());
                }
            }
        }
        boolean refused = selected.isEmpty() || ordered.size() != selected.size();
        if (!refused) {
            for (Long cid : ordered) {
                try {
                    ApplyClaimStatus.checkSettle(id, cid, user, store, audit);
                } catch (InvalidSheetException e) {
                    refused = true;
                    break;
                }
            }
        }
        if (refused) {
            response.send(new BulkSettleResponse(SheetResponse.of(id, store), 0, selected.size()));
            return;
        }
        int batch = store.nextSettleBatch(id);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Long cid : ordered) {
            Rollup before = Rollup.of(id, store);
            ApplyClaimStatus.settle(id, cid, user, store, audit);
            store.setClaimSettleBatch(id, cid, batch);
            if ("SETTLED".equals(store.claimStatus(id, cid))) {
                String due = store.claimDue(id, cid, store.rates(id));
                if (due != null) {
                    total = total.add(new BigDecimal(due));
                }
            }
            Rollup.record(before, id, user, store, audit);
        }
        audit.record(AuditLines.line("BATCH_SETTLED", id, user, "batch=" + batch, "count=" + ordered.size(),
                "total=" + total.setScale(2, RoundingMode.HALF_UP).toPlainString()));
        response.send(new BulkSettleResponse(SheetResponse.of(id, store), ordered.size(), 0));
    }
}
