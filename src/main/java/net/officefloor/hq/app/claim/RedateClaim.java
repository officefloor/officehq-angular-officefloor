package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/date: a steward re-dates an OPEN or PENDING claim. A user
 * who is not a steward, a claim at another status, a claim in a closed period, a new date inside a
 * closed period or after the person's retirement is refused. The due-by stays as it was fixed and a
 * figure bound by a statement stays bound; the claim's period follows the new date, and while
 * per-period numbering is on a claim whose period changes takes the next number of its new period's
 * sequence (its old number is never reused). Writes CLAIM_REDATED (the claim's fields as re-dated,
 * then old=&lt;old date&gt; new=&lt;new date&gt;) and the figures that moved.
 */
public class RedateClaim {
    public void redate(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimRedateRequest request, ClaimStore store, PeriodStore periods, PersonStore people,
            Audit audit, Rollup rollup, SettingsStore settings, ObjectResponse<Claim> response)
            throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String raw = request == null || request.date() == null ? "" : request.date().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        if (!Role.STEWARD.equals(settings.role(sheet, user)))
            throw new InvalidClaimException("Only a steward can re-date a claim.");
        if (!"OPEN".equals(claim.status()) && !"PENDING".equals(claim.status()))
            throw new InvalidClaimException("Only an open or pending claim can be re-dated.");
        LocalDate old = LocalDate.parse(claim.date());
        ClaimGuard.notClosed(periods, sheet, old);
        if (raw.isEmpty()) throw new InvalidClaimException("Enter the claim's new date.");
        LocalDate date;
        try {
            date = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("Enter a date as yyyy-mm-dd.");
        }
        ClaimGuard.notClosed(periods, sheet, date);
        ClaimGuard.notAfterRetirement(people, sheet, claim.personId(), date);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.redate(sheet, id, claim.status(), old, date))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        if (settings.periodNumberingOn(sheet)
                && !Objects.equals(periods.nameOn(sheet, old), periods.nameOn(sheet, date))) {
            Claim moved = store.find(sheet, id);
            store.number(sheet, id, ClaimStatusChanger.numberingSequence(sheet, moved, periods, settings));
        }
        Claim saved = store.find(sheet, id);
        String[] base = saved.auditFields(store.personName(sheet, saved.personId()));
        String[] fields = java.util.Arrays.copyOf(base, base.length + 2);
        fields[base.length] = "old=" + old;
        fields[base.length + 1] = "new=" + date;
        audit.change("CLAIM_REDATED", sheet, user, fields);
        rollup.audit(sheet, user, before);
        response.send(saved);
    }
}
