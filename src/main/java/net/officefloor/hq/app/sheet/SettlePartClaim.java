package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Part-settle an OPEN claim: the amount is split off exactly as {@link SplitClaim} does (the new claim opened by
 * the user), then the new claim is settled at once by the user exactly as a single settle does (going to PENDING
 * when the clerk limit says so). The four-eyes and proof rules are judged on the original claim. A split or a
 * settle that would be refused refuses the whole action and nothing changes. Writes the split's lines and its
 * ROLLUP and TOTALS lines, then the settle's line and the ROLLUP and TOTALS lines of any figures it moved.
 */
public class SettlePartClaim {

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
        long newId = SplitClaim.split(id, cid, amount, user, store, audit,
                () -> ApplyClaimStatus.checkSettle(id, cid, user, store, audit));
        Rollup split = Rollup.of(id, store);
        Rollup.record(figures, id, user, store, audit);
        ApplyClaimStatus.settleSplitOff(id, newId, user, store, audit);
        sheet.set(Rollup.record(split, id, user, store, audit));
    }
}
