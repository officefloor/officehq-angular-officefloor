package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A steward sets a DRAFT, OPEN or PENDING claim's due-by directly. The set due-by stays as set (a holiday
 * added later does not move it); overdue, the late charge, grace and the claim's period follow it.
 * Writes CLAIM_DUE_BY_SET and the rollup lines of any figures that moved. Anyone but a steward, any
 * other status, or a due-by (old or new) in a closed period is refused, writing nothing.
 */
public class SetClaimDueBy {
    public void set(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimDueByRequest request, ClaimRepository claims, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup, ObjectResponse<ClaimResponse> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can set a claim's due-by.");
        if (!List.of("DRAFT", "OPEN", "PENDING").contains(claim.status()))
            throw new InvalidSheetException("A " + claim.status() + " claim's due-by cannot be set.");
        String raw = request == null || request.dueBy() == null ? "" : request.dueBy().trim();
        LocalDate dueBy;
        try {
            if (!raw.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException(raw, raw, 0);
            dueBy = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter the claim's due-by as yyyy-mm-dd.");
        }
        LocalDate old = ClaimRepository.dueByOf(claim);
        periods.requireOpen(id, old, dueBy);
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        claims.overrideDueBy(id, cid, dueBy);
        String number = claim.number();
        audit.record("CLAIM_DUE_BY_SET sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (number == null ? "" : " number=" + number)
                + " old=" + old + " new=" + dueBy);
        rollup.report(id, by, figuresBefore);
        response.send(claims.find(id, cid));
    }
}
