package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/lines: add a line (label, quantity, unit amount) to a
 * DRAFT claim; its amount becomes the total of its lines. Adding a line counts as editing the claim:
 * a claim that is not a DRAFT, in a closed period or locked by another user is refused, as are a blank
 * label, a quantity that is not a whole number of at least 1 and a unit amount with more than two
 * decimals. Writes CLAIM_LINE_ADDED (the claim's fields with its new amount, then label=, qty=, unit=).
 */
public class AddClaimLine {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLineRequest request, SheetStore sheets, ClaimStore store, PeriodStore periods,
            SettingsStore roles, Rollup rollup, Audit audit, ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        String label = request.label() == null ? "" : request.label().trim();
        if (label.isEmpty()) throw new InvalidClaimException("Enter a label.");
        if (label.length() > 200) throw new InvalidClaimException("The label is too long.");
        int qty = ClaimLines.qty(request.qty());
        long unit = ClaimLines.unit(request.unit());
        long id = UnlockClaim.id(claimId);
        Claim was = store.find(sheet, id);
        if (was == null) throw new InvalidClaimException("No such claim on this sheet.");
        if (!"DRAFT".equals(was.status()))
            throw new InvalidClaimException("Only a draft claim can have lines added.");
        ClaimGuard.notLockedByOther(was, user);
        ClaimGuard.notClosed(periods, sheet, was);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.addLine(sheet, id, user, label, qty, unit))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        Claim saved = store.find(sheet, id);
        String[] base = saved.auditFields(store.personName(sheet, saved.personId()));
        String[] fields = java.util.Arrays.copyOf(base, base.length + 3);
        fields[base.length] = "label=" + label;
        fields[base.length + 1] = "qty=" + qty;
        fields[base.length + 2] = "unit=" + Claim.money(unit);
        audit.change("CLAIM_LINE_ADDED", sheet, user, fields);
        rollup.audit(sheet, user, before);
        response.send(saved);
    }
}
