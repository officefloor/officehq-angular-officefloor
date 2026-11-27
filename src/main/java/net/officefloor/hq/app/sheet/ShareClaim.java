package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Share a claim with another person on the sheet, with a share percent (at most two decimals, more than 0.00). The
 * claim's own person, a person already holding a share of it, shares totalling more than 100.00, or a SETTLED, VOID or
 * DELETED claim are refused and nothing changes. Each holder's due-total counts their part (the claim's amount times their
 * share / 100, times the rate of the holder's own grade in force on the claim's date / 100, rounded like the claim;
 * 0.00 when that grade has no rate; a settled claim keeps its parts as frozen at its settled due times the share / 100);
 * the claim's own person counts the due less the parts. Writes CLAIM_SHARED naming
 * the claim, ending with= share=, then the ROLLUP and TOTALS lines of any figures it moved.
 */
public class ShareClaim {

    private static final Pattern SHARE = Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ShareRequest request, @RequestHeader(name = "X-User", required = false) String user,
            SheetStore store, Audit audit, Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        store.ensure(id);
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        if ("SETTLED".equals(status) || "VOID".equals(status) || "DELETED".equals(status)) {
            throw new InvalidSheetException("A " + status + " claim cannot be shared.");
        }
        if (request == null || request.personId() == null) {
            throw new InvalidSheetException("Choose a person to share the claim with.");
        }
        long with = request.personId();
        String name = store.findPersonName(id, with);
        if (name == null) {
            throw new InvalidSheetException("There is no such person.");
        }
        Long own = store.claimPersonId(id, cid);
        if (own != null && own == with) {
            throw new InvalidSheetException("A claim cannot be shared with its own person.");
        }
        String raw = request.share() == null ? "" : request.share().strip();
        if (!SHARE.matcher(raw).matches()) {
            throw new InvalidSheetException("The share must be a number with at most two decimals.");
        }
        BigDecimal share = new BigDecimal(raw).setScale(2);
        if (share.signum() <= 0) {
            throw new InvalidSheetException("The share must be more than 0.00.");
        }
        if (store.holdsShare(id, cid, with)) {
            throw new InvalidSheetException(name + " already holds a share of this claim.");
        }
        if (store.sharedTotal(id, cid).add(share).compareTo(new BigDecimal("100.00")) > 0) {
            throw new InvalidSheetException("The shares of a claim cannot total more than 100.00.");
        }
        Rollup figures = Rollup.of(id, store);
        store.addClaimShare(id, cid, with, share);
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        String number = store.claimNumber(id, cid);
        audit.record(AuditLines.line("CLAIM_SHARED", id, user, "person=" + facts.person(),
                "amount=" + facts.amount(), "date=" + facts.date(), number == null ? null : "number=" + number,
                "with=" + name, "share=" + share.toPlainString()));
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }
}
