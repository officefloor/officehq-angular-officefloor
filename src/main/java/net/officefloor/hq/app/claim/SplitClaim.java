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
 * POST /api/sheets/{sheetId}/claims/{claimId}/split: split an amount off an OPEN claim into a new OPEN claim,
 * audit it (CLAIM_SPLIT naming the original with its remaining amount and ending into=, CLAIM_OPENED for the
 * new claim, then the roll-up) and answer with both. Refused, writing nothing, for a claim that is not OPEN
 * or is deferred, an amount not more than 0 and less than the claim's, a claim dated in a closed period, or
 * a user whose role may not open a claim.
 */
public class SplitClaim {
    private static final java.util.regex.Pattern AMOUNT = java.util.regex.Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public void split(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody SplitRequest request, ClaimStore store, PeriodStore periods,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<SplitResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        String raw = request == null || request.amount() == null ? "" : request.amount().trim();
        if (raw.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the amount to split off the claim.");
        }
        if (!AMOUNT.matcher(raw).matches()) {
            throw new InvalidSheetRequestException("Enter an amount more than 0.00 with up to two decimals.");
        }
        BigDecimal amount = new BigDecimal(raw).setScale(2);
        Claim existing = store.find(sheet, id);
        if (existing != null) {
            periods.refuseIfClosed(sheet, LocalDate.parse(existing.dueBy()));
        }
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
        response.send(new SplitResult(after, made));
    }
}
