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
 * of settling one claim: one that goes PENDING counts as settled; one that cannot be settled is left as it is
 * and counted as refused. One that settles at least one claim is the sheet's next settle batch.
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
        int settled = 0;
        List<Claim> claims = new ArrayList<>();
        for (long id : ordered) {
            try {
                claims.add(ClaimStatusChanger.change(sheet, user, "settle", id, store, periods, settings, audit, rollup));
                settled++;
            } catch (InvalidClaimException e) {
                // left as it is: counted as refused below
            }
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
        }
        response.send(new BulkSettled(settled, selected.size() - settled, claims, batch));
    }
}
