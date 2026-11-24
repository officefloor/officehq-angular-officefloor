package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/settle: settle the selected claims together, by the signed-in user. They are taken in list
 * order (people in the order they were added, each person's claims newest first), each by the rules
 * of settling one claim: one that goes PENDING counts as settled. All or nothing: if any selected claim cannot be
 * settled, none is, every one counts as refused and nothing is written. Otherwise the settle is the sheet's next
 * settle batch, written after the claims' own lines as BATCH_SETTLED batch= count= total= (the SETTLED ones' frozen figures).
 */
public class BulkSettleClaims {
    public void settle(@PathVariable("sheetId") String sheetId, @RequestBody BulkSettleRequest request, ClaimStore store,
            PersonStore people, PeriodStore periods, SettingsStore settings, Audit audit, Rollup rollup,
            ObjectResponse<BulkSettled> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        Set<Long> selected = new HashSet<>();
        if (request.claimIds() != null) for (Long id : request.claimIds()) if (id != null) selected.add(id);
        if (selected.isEmpty()) throw new InvalidClaimException("Select the claims to settle.");
        List<Long> ordered = new ArrayList<>();
        for (Person p : people.list(sheet))
            for (Claim c : store.listOf(sheet, p.id())) if (selected.contains(c.id())) ordered.add(c.id());
        // All or nothing: if any selected claim would be refused (a selected id not on the sheet too),
        // none is settled, every one counts as refused and nothing is written.
        boolean refused = ordered.size() < selected.size();
        for (long id : ordered) {
            if (refused) break;
            try {
                ClaimStatusChanger.check(sheet, user, "settle", id, store, periods, settings, rollup);
            } catch (InvalidClaimException e) {
                refused = true;
            }
        }
        if (refused) {
            response.send(new BulkSettled(0, selected.size(), List.of(), null));
            return;
        }
        int settled = 0;
        List<Claim> claims = new ArrayList<>();
        java.math.BigDecimal total = java.math.BigDecimal.ZERO;
        for (long id : ordered) {
            Claim c = ClaimStatusChanger.change(sheet, user, "settle", id, store, periods, settings, audit, rollup);
            claims.add(c);
            settled++;
            if ("SETTLED".equals(c.status()) && c.due() != null && !"n/a".equals(c.due()))
                total = total.add(new java.math.BigDecimal(c.due().replaceAll("[^0-9.-]", "")));
        }
        // A bulk settle that settles at least one claim is the sheet's next batch; each claim it settled carries its number.
        Integer batch = null;
        if (settled > 0) {
            batch = store.nextBatch(sheet);
            List<Claim> marked = new ArrayList<>();
            for (Claim c : claims) {
                store.setBatch(sheet, c.id(), batch);
                Claim now = store.find(sheet, c.id());
                marked.add(now == null ? c : now);
            }
            claims = marked;
            audit.change("BATCH_SETTLED", sheet, user, "batch=" + batch, "count=" + settled,
                    "total=" + total.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        }
        response.send(new BulkSettled(settled, selected.size() - settled, claims, batch));
    }
}
