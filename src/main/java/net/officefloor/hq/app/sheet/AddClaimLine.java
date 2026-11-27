package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a line to a draft claim: a label, a whole quantity (at least 1) and a unit amount (at most two decimals).
 * The claim's amount becomes its lines' quantities times unit amounts added up, and adding the line counts as
 * editing the claim. CLAIM_LINE_ADDED is written naming the claim with its new amount, ending label= qty= unit=.
 * A bad field, a viewer, an archived sheet, a claim that is not a draft, one whose due-by is in a closed period
 * or one locked by another user is refused and nothing is written.
 */
public class AddClaimLine {

    private static final Pattern QTY = Pattern.compile("\\d{1,9}");

    private static final Pattern UNIT = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLineRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        String label = request == null || request.label() == null ? "" : request.label().strip();
        if (label.isEmpty()) {
            throw new InvalidSheetException("A line needs a label.");
        }
        if (label.length() > 200) {
            throw new InvalidSheetException("A line's label can be at most 200 characters.");
        }
        String qtyText = request.qty() == null ? "" : request.qty().strip();
        if (!QTY.matcher(qtyText).matches() || Integer.parseInt(qtyText) < 1) {
            throw new InvalidSheetException("A line's quantity must be a whole number, at least 1.");
        }
        int qty = Integer.parseInt(qtyText);
        String unitText = request.unit() == null ? "" : request.unit().strip();
        if (!UNIT.matcher(unitText).matches()) {
            throw new InvalidSheetException("A line's unit amount must be a number with at most two decimals.");
        }
        BigDecimal unit = new BigDecimal(unitText).setScale(2);
        store.ensure(id);
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        if (!"DRAFT".equals(status)) {
            throw new InvalidSheetException("A " + status + " claim cannot be edited; only a draft can.");
        }
        String who = user == null ? "" : user.trim();
        String lockedBy = store.claimLockedBy(id, cid);
        if (lockedBy != null && !lockedBy.equals(who)) {
            throw new InvalidSheetException("The claim is being edited by " + lockedBy + ".");
        }
        store.checkOpenPeriodOfClaim(id, cid);
        Rollup before = Rollup.of(id, store);
        if (!store.addClaimLine(id, cid, label, qty, unit, user == null ? null : who)) {
            throw new InvalidSheetException("Only a draft claim can be edited.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        String line = AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_LINE_ADDED", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date());
        audit.record(line + " label=" + label + " qty=" + qty + " unit=" + unit.toPlainString());
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
