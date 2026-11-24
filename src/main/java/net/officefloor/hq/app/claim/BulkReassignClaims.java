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
 * POST /api/sheets/{sheetId}/claims/reassign: move the selected claims to one person together, by the
 * signed-in user. They are taken in list order (people in the order they were added, each person's
 * claims newest first), each by the rules of moving one claim, with its CLAIM_REASSIGNED and rollup
 * lines; one that cannot be moved is left as it is and counted as refused.
 */
public class BulkReassignClaims {
    public void reassign(@PathVariable("sheetId") String sheetId, @RequestBody BulkReassignRequest request,
            ClaimStore store, PersonStore people, PeriodStore periods, SettingsStore settings, Audit audit,
            Rollup rollup, ObjectResponse<BulkReassigned> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        Set<Long> selected = new HashSet<>();
        if (request.claimIds() != null) for (Long id : request.claimIds()) if (id != null) selected.add(id);
        if (selected.isEmpty()) throw new InvalidClaimException("Select the claims to move.");
        if (request.personId() == null) throw new InvalidClaimException("Choose the person to move the claims to.");
        if (people.find(sheet, request.personId()) == null)
            throw new InvalidClaimException("Choose a person on this sheet.");
        List<Long> ordered = new ArrayList<>();
        for (Person p : people.list(sheet))
            for (Claim c : store.listOf(sheet, p.id())) if (selected.contains(c.id())) ordered.add(c.id());
        int moved = 0;
        List<Claim> claims = new ArrayList<>();
        for (long id : ordered) {
            try {
                claims.add(ClaimReassigner.reassign(sheet, user, id, request.personId(), true, store, people, periods,
                        settings, audit, rollup));
                moved++;
            } catch (InvalidClaimException e) {
                // left as it is: counted as refused below
            }
        }
        response.send(new BulkReassigned(moved, selected.size() - moved, claims));
    }
}
