package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add a line to a DRAFT claim: a label, a whole quantity (at least 1) and a unit amount (at most two
 * decimals). The claim's amount becomes the sum of its lines' quantities times unit amounts, and
 * CLAIM_LINE_ADDED is written. Adding a line is an edit of the claim: a claim that is not a DRAFT, whose
 * due-by is in a closed period, or whose editor another user holds is refused, writing nothing.
 */
public class AddClaimLine {
    public void line(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLineRequest request, ClaimRepository claims, PeriodRepository periods,
            PersonRepository people, SettingRepository settings, Audit audit, Rollup rollup,
            ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long cid = ClaimIds.parse(claimId);
        String label = request == null || request.label() == null ? "" : request.label().trim();
        if (label.isEmpty()) throw new InvalidSheetException("Enter a label for the line.");
        if (label.length() > 200) throw new InvalidSheetException("A line's label is at most 200 characters.");
        String rawQty = request.qty() == null ? "" : request.qty().trim();
        if (!rawQty.matches("\\d{1,6}") || Integer.parseInt(rawQty) < 1)
            throw new InvalidSheetException("Enter a whole quantity of at least 1.");
        int qty = Integer.parseInt(rawQty);
        String rawUnit = request.unit() == null ? "" : request.unit().trim();
        if (!rawUnit.matches("\\d{1,10}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter a unit amount with at most two decimals.");
        BigDecimal unit = new BigDecimal(rawUnit).setScale(2);
        ClaimResponse current = claims.find(id, cid);
        if (current == null) throw new InvalidSheetException("No such claim.");
        LocalDate today = claims.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        if (!"DRAFT".equals(current.status()))
            throw new InvalidSheetException("A " + current.status() + " claim cannot be edited; void it and add a new one.");
        if (current.lockedBy() != null && !current.lockedBy().equals(by))
            throw new InvalidSheetException("The claim is being edited by " + current.lockedBy() + ".");
        periods.requireOpen(id, ClaimRepository.dueByOf(current));
        people.requireNotRetiredOn(id, current.personId(), LocalDate.parse(current.date()));
        String personName = claims.personName(id, current.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        claims.addLine(id, cid, label, qty, unit);
        BigDecimal amount = claims.linesTotal(id, cid);
        if (!claims.setDraftAmount(id, cid, amount))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        claims.setEditedBy(id, cid, by);
        audit.record("CLAIM_LINE_ADDED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + amount.toPlainString() + " date=" + current.date()
                + " label=" + label + " qty=" + qty + " unit=" + unit.toPlainString());
        rollup.report(id, by, figuresBefore);
        response.send(claims.find(id, cid));
    }
}
