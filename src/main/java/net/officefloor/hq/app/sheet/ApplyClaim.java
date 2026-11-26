package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** Edit a claim's amount, date and note. A bad field or an unknown claim is refused. */
public class ApplyClaim {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet)
            throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long cid = Claims.id(claimId, "No such claim on this sheet.");
        BigDecimal amount = Claims.amount(request);
        String note = Claims.note(request);
        store.ensure(id);
        Rollup before = Rollup.of(id, store);
        LocalDate date = Claims.date(request, store.today(id));
        store.checkOpenPeriod(id, store.claimDate(id, cid));
        store.checkOpenPeriod(id, date);
        if (!store.updateClaim(id, cid, amount, date, note)) {
            throw new InvalidSheetException("No such claim on this sheet.");
        }
        audit.record(AuditLines.claimLine(store.claimNumber(id, cid), "CLAIM_EDITED", id, user, "person=" + store.claimPersonName(id, cid),
                "amount=" + amount.toPlainString(), "date=" + date));
        sheet.set(Rollup.record(before, id, user, store, audit));
    }
}
