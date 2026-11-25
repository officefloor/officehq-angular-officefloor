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
 * POST /api/sheets/{sheetId}/claims/void: void the selected claims together, by the signed-in user, with one
 * reason. They are taken in list order (people in the order they were added, each person's claims newest
 * first), each exactly as the row's void (its CLAIM_VOIDED and rollup lines). Each one that cannot be voided
 * is left as it is and counted as refused.
 */
public class BulkVoidClaims {
    public void voidClaims(@PathVariable("sheetId") String sheetId, @RequestBody BulkVoidRequest request,
            ClaimStore store, PersonStore people, PeriodStore periods, SettingsStore settings, Audit audit,
            Rollup rollup, ObjectResponse<BulkVoided> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        String reason = request.reason() == null ? "" : request.reason().trim();
        Set<Long> selected = new HashSet<>();
        if (request.claimIds() != null) for (Long id : request.claimIds()) if (id != null) selected.add(id);
        if (selected.isEmpty()) throw new InvalidClaimException("Select the claims to void.");
        List<Long> ordered = new ArrayList<>();
        for (Person p : people.list(sheet))
            for (Claim c : store.listOf(sheet, p.id())) if (selected.contains(c.id())) ordered.add(c.id());
        int voided = 0;
        List<Claim> claims = new ArrayList<>();
        for (long id : ordered) {
            try {
                claims.add(ClaimStatusChanger.change(sheet, user, "void", reason, id, store, periods, settings,
                        audit, rollup));
                voided++;
            } catch (InvalidClaimException e) {
                // left as it is: counted as refused below
            }
        }
        response.send(new BulkVoided(voided, selected.size() - voided, claims));
    }
}
