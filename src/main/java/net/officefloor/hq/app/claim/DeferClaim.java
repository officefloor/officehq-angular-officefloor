package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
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
 * PUT /api/sheets/{sheetId}/claims/{claimId}/defer: defer an OPEN claim to a date after the sheet's today,
 * audit it (CLAIM_DEFERRED ending until=, then the roll-up) and answer with it. Refused, writing nothing,
 * for a claim that is not OPEN, a date not after the sheet's today, or a claim dated in a closed period.
 */
public class DeferClaim {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void defer(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody DeferRequest request, ClaimStore store, PeriodStore periods,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        String raw = request == null || request.until() == null ? "" : request.until().trim();
        if (raw.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the date to defer the claim until.");
        }
        LocalDate until;
        try {
            until = LocalDate.parse(raw, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
        }
        Claim existing = store.find(sheet, id);
        if (existing != null) {
            periods.refuseIfClosed(sheet, LocalDate.parse(existing.dueBy()));
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        ClaimStore.Deferred deferred = store.defer(sheet, id, until);
        Claim after = deferred.after();
        audit.record("CLAIM_DEFERRED sheet=" + sheet + " by=" + by + " person="
                + store.personName(sheet, after.personId()) + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : "") + " until=" + after.deferredUntil());
        rollup.report(sheet, by, before);
        response.send(after);
    }
}
