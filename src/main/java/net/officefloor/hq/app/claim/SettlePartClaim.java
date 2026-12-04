package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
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
 * POST /api/sheets/{sheetId}/claims/{claimId}/settle-part: part-settle an OPEN claim. The amount is split off
 * exactly as a split does (audited as a split), then the new claim is settled by the signed-in user exactly as
 * a settle does (PENDING for a clerk above the clerk limit; audited as a settle) and both are answered. The
 * four-eyes rules and the proof rule are judged on the original claim. A split or a settle that would be
 * refused refuses the whole part-settle, writing nothing.
 */
public class SettlePartClaim {
    private static final java.util.regex.Pattern AMOUNT = java.util.regex.Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public void settlePart(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody SplitRequest request, ClaimStore store, PeriodStore periods,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            net.officefloor.hq.app.person.WatchStore watches,
            ObjectResponse<SplitResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        String raw = request == null || request.amount() == null ? "" : request.amount().trim();
        if (raw.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the amount to settle off the claim.");
        }
        if (!AMOUNT.matcher(raw).matches()) {
            throw new InvalidSheetRequestException("Enter an amount more than 0.00 with up to two decimals.");
        }
        BigDecimal amount = new BigDecimal(raw).setScale(2);
        Claim existing = store.find(sheet, id);
        if (existing == null) {
            throw new InvalidSheetRequestException(ClaimStore.NO_CLAIM);
        }
        // everything that could refuse is judged before anything is written
        periods.refuseIfClosed(sheet, LocalDate.parse(existing.dueBy()));
        // the settle's rules (role, deferral, four-eyes, proof) judged on the original claim
        store.checkStatus(sheet, id, ClaimStatus.transition("settle"), by);
        periods.refuseIfClosed(sheet, store.splitDueBy(sheet, existing));

        Rollup.Snapshot before = rollup.snapshot(sheet);
        ClaimStore.Split split = store.split(sheet, id, amount, by);
        Claim after = split.after();
        Claim made = split.split();
        String person = store.personName(sheet, after.personId());
        audit.record("CLAIM_SPLIT sheet=" + sheet + " by=" + by + " person=" + person + " amount=" + after.amount()
                + " date=" + after.date() + (after.number() != null ? " number=" + after.number() : "")
                + " into=" + (made.number() != null ? made.number() : ""));
        audit.record(ClaimAudit.statusLine("CLAIM_OPENED", sheet, by, person, made, ""));
        rollup.report(sheet, by, before);

        Rollup.Snapshot beforeSettle = rollup.snapshot(sheet);
        ClaimStore.Changed change = store.settleSplitOff(sheet, made.id(), by);
        Claim settled = change.after();
        audit.record(ClaimAudit.statusLine(change.made().event(), sheet, by, person, settled, ""));
        if (ClaimStatus.SETTLED.equals(settled.status())) {
            Notify.watchers(audit, watches, sheet, by, person, settled);
        }
        rollup.report(sheet, by, beforeSettle);
        response.send(new SplitResult(after, settled));
    }
}
