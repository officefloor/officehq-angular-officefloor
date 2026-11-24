package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.settings.Role;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/defer: defer an OPEN claim until a date after the
 * sheet's today. A claim that is not OPEN, a date not after today, or a claim dated in a closed
 * period is refused. Writes CLAIM_DEFERRED (the claim's fields, then until=&lt;date&gt;) and the
 * figures that moved.
 */
public class DeferClaim {
    public void defer(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimDeferRequest request, ClaimStore store, PeriodStore periods, Audit audit, Rollup rollup,
            SettingsStore roles, ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String raw = request == null || request.until() == null ? "" : request.until().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        if (!"OPEN".equals(claim.status())) throw new InvalidClaimException("Only an open claim can be deferred.");
        ClaimGuard.notClosed(periods, sheet, LocalDate.parse(claim.date()));
        if (raw.isEmpty()) throw new InvalidClaimException("Enter the date to defer the claim until.");
        LocalDate until;
        try {
            until = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("Enter a date as yyyy-mm-dd.");
        }
        LocalDate today = store.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        if (!until.isAfter(today)) throw new InvalidClaimException("Defer the claim to a date after today.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.defer(sheet, id, until))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        Claim saved = store.find(sheet, id);
        String[] base = claim.auditFields(store.personName(sheet, saved.personId()));
        String[] fields = java.util.Arrays.copyOf(base, base.length + 1);
        fields[base.length] = "until=" + until;
        audit.change("CLAIM_DEFERRED", sheet, user, fields);
        rollup.audit(sheet, user, before);
        response.send(saved);
    }
}
