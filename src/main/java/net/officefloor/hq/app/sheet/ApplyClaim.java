package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Edit a draft claim's amount, date and note. A bad field, an unknown claim or a claim that is not a draft
 * (to change an open claim, void it and add a new one) is refused.
 */
public class ApplyClaim {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        BigDecimal amount = Claims.amount(request);
        String note = Claims.note(request);
        String ref = Claims.ref(request);
        java.util.List<String> tags = Claims.tags(request);
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        LocalDate date = Claims.date(request, store.today(id));
        String status = store.claimStatus(id, cid);
        if (status == null) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        if (!"DRAFT".equals(status)) {
            throw new InvalidSheetException("A " + status + " claim cannot be edited; only a draft can.");
        }
        String lockedBy = store.claimLockedBy(id, cid);
        if (lockedBy != null && !lockedBy.equals(user == null ? "" : user.trim())) {
            throw new InvalidSheetException("The claim is being edited by " + lockedBy + ".");
        }
        store.checkOpenPeriodOfClaim(id, cid);
        BigDecimal lineTotal = store.claimLineTotal(id, cid);
        if (lineTotal != null && lineTotal.compareTo(amount) != 0) {
            throw new InvalidSheetException("The claim's amount is the sum of its lines (" + lineTotal.toPlainString()
                    + "); it cannot be typed.");
        }
        Long pid = store.claimPersonId(id, cid);
        if (pid != null) {
            store.checkNotRetired(id, pid, date);
        }
        synchronized (store) {
            String corrects = Claims.corrects(request, amount, id, pid == null ? -1 : pid, store, cid);
            Claims.checkRef(id, ref, cid, store);
            if (!store.updateDraftClaim(id, cid, amount, date, note, corrects,
                    user == null ? null : user.trim())) {
                throw new InvalidSheetException("Only a draft claim can be edited.");
            }
            store.setClaimRef(id, cid, ref);
            if (tags != null) {
                store.setClaimTags(id, cid, tags);
            }
        }
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_EDITED", id, user, "person=" + store.claimPersonName(id, cid),
                "amount=" + amount.toPlainString(), "date=" + date));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
