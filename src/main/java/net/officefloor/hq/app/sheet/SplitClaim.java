package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Split an OPEN claim: an amount (more than 0.00 and less than the claim's amount) goes to a new OPEN claim with
 * the same date and note, no number (it takes one when settled), opened by the user, its due-by fixed now and split-from the original's
 * number; the original keeps the rest and loses any figure a statement bound it to. A claim that is not OPEN, is
 * deferred or whose due-by is in a closed period (the original alone is judged), or a user whose role may not open a claim, is refused and nothing
 * changes. Writes CLAIM_SPLIT (the original with its remaining amount, ending into=), CLAIM_OPENED for the new
 * claim, then the ROLLUP and TOTALS lines of the figures it moved.
 */
public class SplitClaim {

    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody SplitRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        BigDecimal amount = Claims.amount(new ClaimRequest(request == null ? null : request.amount(), null, null,
                null, null, null));
        store.ensure(id);
        Rollup figures = Rollup.of(id, store);
        split(id, cid, amount, user, store, audit, () -> {
        });
        sheet.set(Rollup.record(figures, id, user, store, audit));
    }

    /** A further check run after the split's own, before anything is written: it refuses by throwing. */
    @FunctionalInterface
    interface Check {
        void check() throws InvalidSheetException;
    }

    /**
     * Split {@code amount} off claim {@code cid} as {@code user} by the rules above, auditing CLAIM_SPLIT and
     * CLAIM_OPENED (not the ROLLUP and TOTALS lines); returns the new claim's id. A refusal throws before any write.
     */
    static long split(String id, long cid, BigDecimal amount, String user, SheetStore store, Audit audit,
            Check beforeWrite) throws InvalidSheetException {
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        store.checkOpenPeriodOfClaim(id, cid);
        if (!"OPEN".equals(status)) {
            throw new InvalidSheetException("Only an OPEN claim can be split; this one is " + status + ".");
        }
        if (store.isDeferred(id, cid)) {
            throw new InvalidSheetException("A deferred claim cannot be split.");
        }
        String by = user == null ? null : user.trim();
        Permissions.check(id, "open", by, store, "Your role may not open a claim, so it may not split one.");
        BigDecimal whole = new BigDecimal(store.claimFacts(id, cid).amount());
        if (amount.signum() <= 0 || amount.compareTo(whole) >= 0) {
            throw new InvalidSheetException("The amount split off must be more than 0.00 and less than the claim's "
                    + "amount (" + whole.toPlainString() + ").");
        }
        beforeWrite.check();
        Long newId = store.splitClaim(id, cid, amount, by);
        if (newId == null) {
            throw new InvalidSheetException("The claim changed meanwhile; reload the sheet.");
        }
        SheetStore.ClaimFacts facts = store.claimFacts(id, cid);
        String into = store.claimNumber(id, newId);
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_SPLIT", id, user,
                "person=" + facts.person(), "amount=" + facts.amount(), "date=" + facts.date())
                + " into=" + (into == null ? "" : into));
        SheetStore.ClaimFacts added = store.claimFacts(id, newId);
        audit.record(AuditLines.claimLine(into, "CLAIM_OPENED", id, user, "person=" + added.person(),
                "amount=" + added.amount(), "date=" + added.date()));
        return newId;
    }
}
