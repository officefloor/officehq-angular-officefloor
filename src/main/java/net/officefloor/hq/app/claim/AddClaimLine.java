package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/lines: add a line (label, quantity, unit amount) to a DRAFT
 * claim; its amount becomes the quantities times the unit amounts added up. Adding a line edits the claim.
 * Audited as CLAIM_LINE_ADDED naming the claim with its new amount, ending label= qty= unit=. Refused, writing
 * nothing, for an empty label, a quantity that is not a whole number at least 1, a unit amount that is not
 * a non-negative amount with up to two decimals, a claim that is not a DRAFT, one in a closed period, or one
 * whose lock another user holds.
 */
public class AddClaimLine {
    public void line(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody LineRequest request, ClaimStore store, PeriodStore periods, ClaimLockStore locks,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        String label = request == null || request.label() == null ? ""
                : request.label().replaceAll("\\s+", " ").trim();
        String qtyText = request == null || request.qty() == null ? "" : request.qty().trim();
        String unitText = request == null || request.unit() == null ? "" : request.unit().trim();
        if (label.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the line's label.");
        }
        if (label.length() > 4000) {
            throw new InvalidSheetRequestException("A line's label is at most 4000 characters.");
        }
        if (!qtyText.matches("\\d{1,9}") || Integer.parseInt(qtyText) < 1) {
            throw new InvalidSheetRequestException("Enter a quantity: a whole number, at least 1.");
        }
        if (!unitText.matches("\\d{1,15}(\\.\\d{1,2})?")) {
            throw new InvalidSheetRequestException("Enter a unit amount with up to two decimals.");
        }
        int qty = Integer.parseInt(qtyText);
        BigDecimal unit = new BigDecimal(unitText).setScale(2);
        Claim existing = store.find(sheet, id);
        if (existing == null) {
            throw new InvalidSheetRequestException(ClaimStore.NO_CLAIM);
        }
        String holder = locks.holder(sheet, id);
        if (holder != null && !holder.equals(by)) {
            throw new ClaimLockedException(holder);
        }
        if (!ClaimStatus.DRAFT.equals(existing.status())) {
            throw new ClaimNotDraftException();
        }
        periods.refuseIfClosed(sheet, java.time.LocalDate.parse(existing.dueBy()));
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim after = store.addLine(sheet, id, by, label, qty, unit);
        audit.record("CLAIM_LINE_ADDED sheet=" + sheet + " by=" + by + " person="
                + store.personName(sheet, after.personId()) + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : "") + " label=" + label + " qty=" + qty
                + " unit=" + unit.toPlainString());
        rollup.report(sheet, by, before);
        response.send(after);
    }
}
