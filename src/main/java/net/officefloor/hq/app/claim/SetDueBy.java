package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/due-by: a steward sets a DRAFT, OPEN or PENDING claim's
 * due-by directly. A user who is not a steward, a claim at another status, or a claim whose old or new
 * due-by is in a closed period is refused. A due-by set this way stays as set: a holiday added later does
 * not move it; overdue, the late charge, grace and the claim's period follow it. Writes CLAIM_DUE_BY_SET
 * (the claim's fields, then old=&lt;old due-by&gt; new=&lt;new due-by&gt;) and the figures that moved.
 */
public class SetDueBy {
    public void set(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimDueByRequest request, ClaimStore store, PeriodStore periods, Audit audit,
            Rollup rollup, SettingsStore settings, ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String raw = request == null || request.dueBy() == null ? "" : request.dueBy().trim();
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
            throw new InvalidClaimException("Only a steward can set a claim's due-by.");
        String status = claim.status();
        if (!"DRAFT".equals(status) && !"OPEN".equals(status) && !"PENDING".equals(status))
            throw new InvalidClaimException("Only a draft, open or pending claim can have its due-by set.");
        ClaimGuard.notClosed(periods, sheet, claim);
        if (raw.isEmpty()) throw new InvalidClaimException("Enter the claim's new due-by.");
        LocalDate dueBy;
        try {
            dueBy = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("Enter a date as yyyy-mm-dd.");
        }
        ClaimGuard.notClosed(periods, sheet, dueBy);
        LocalDate old = LocalDate.parse(claim.dueBy());
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.setDueBy(sheet, id, status, old, dueBy))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        Claim saved = store.find(sheet, id);
        String[] base = saved.auditFields(store.personName(sheet, saved.personId()));
        String[] fields = java.util.Arrays.copyOf(base, base.length + 2);
        fields[base.length] = "old=" + old;
        fields[base.length + 1] = "new=" + dueBy;
        audit.change("CLAIM_DUE_BY_SET", sheet, user, fields);
        rollup.audit(sheet, user, before);
        response.send(saved);
    }
}
