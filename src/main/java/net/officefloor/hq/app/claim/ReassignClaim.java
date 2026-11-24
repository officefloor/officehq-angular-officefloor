package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.settings.Role;
import java.time.LocalDate;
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
 * PUT /api/sheets/{sheetId}/claims/{claimId}/person: a user whose role may reassign (by the permission
 * matrix; a steward by default) moves a DRAFT, OPEN or PENDING claim
 * to another person on the sheet. It keeps its number and date, loses any figure a statement bound
 * it to (live again until its new person's next statement) and is listed as its new person's newest
 * claim. SETTLED and VOID claims cannot move.
 */
public class ReassignClaim {
    public void reassign(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimReassignRequest request, ClaimStore store, PersonStore people, PeriodStore periods,
            SettingsStore settings, Audit audit, Rollup rollup, ObjectResponse<Claim> response)
            throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        String refusal = settings.refusal(sheet, user, "reassign", "move a claim to another person");
        if (refusal != null) throw new InvalidClaimException(refusal);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        String status = claim.status();
        if (!"DRAFT".equals(status) && !"OPEN".equals(status) && !"PENDING".equals(status))
            throw new InvalidClaimException("Only a draft, open or pending claim can be moved.");
        if (request.personId() == null) throw new InvalidClaimException("Choose the person to move the claim to.");
        Person to = people.find(sheet, request.personId());
        if (to == null) throw new InvalidClaimException("Choose a person on this sheet.");
        if (to.id() == claim.personId()) throw new InvalidClaimException("The claim is already this person's.");
        if (claim.corrects() != null)
            throw new InvalidClaimException("A correction stays with the person whose claim it corrects.");
        LocalDate date = LocalDate.parse(claim.date());
        ClaimGuard.notClosed(periods, sheet, claim);
        ClaimGuard.notAfterRetirement(people, sheet, to.id(), date);
        String fromName = store.personName(sheet, claim.personId());
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.reassign(sheet, id, claim.personId(), status, to.id()))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        Claim saved = store.find(sheet, id);
        String[] base = saved.auditFields(to.name());
        String[] fields = java.util.Arrays.copyOf(base, base.length + 2);
        fields[base.length] = "from=" + fromName;
        fields[base.length + 1] = "to=" + to.name();
        audit.change("CLAIM_REASSIGNED", sheet, user, fields);
        rollup.audit(sheet, user, before);
        response.send(saved);
    }
}
