package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/remind: remind an OPEN or PENDING claim, recording the
 * sheet's today as its reminded date. A claim is reminded at most once per sheet-today; a second
 * reminder that day, a claim in any other status, a viewer or an archived sheet is refused and writes
 * nothing. Writes REMIND (the claim's fields). When the sheet's escalation gap is set and the claim's
 * previous reminder was at least that many days before the sheet's today, the claim is escalated: ESCALATE
 * (the claim's fields) is written after the REMIND line, once per claim ever.
 */
public class RemindClaim {
    public void remind(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLockRequest request, ClaimStore store, SettingsStore roles, Audit audit,
            ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long id = UnlockClaim.id(claimId);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        if (!"OPEN".equals(claim.status()) && !"PENDING".equals(claim.status()))
            throw new InvalidClaimException("Only an open or pending claim can be reminded.");
        LocalDate today = store.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        if (today.toString().equals(claim.remindedOn()))
            throw new InvalidClaimException("This claim was already reminded today.");
        if (!store.remind(sheet, id, today))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        Integer gap = roles.escalateAfter(sheet);
        boolean escalate = gap != null && claim.remindedOn() != null
                && !LocalDate.parse(claim.remindedOn()).plusDays(gap).isAfter(today)
                && store.escalate(sheet, id);
        String[] fields = claim.auditFields(store.personName(sheet, claim.personId()));
        audit.change("REMIND", sheet, user, fields);
        if (escalate) audit.change("ESCALATE", sheet, user, fields);
        response.send(store.find(sheet, id));
    }
}
