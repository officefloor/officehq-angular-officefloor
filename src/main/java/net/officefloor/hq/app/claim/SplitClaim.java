package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Split an amount off an OPEN claim: the claim keeps the rest and loses any figure a statement bound it
 * to; a new OPEN claim with the amount split off, the same date and note, the next number, opened by the
 * user, its due-by fixed now from the terms in force on the sheet's today and naming the original's number as
 * split-from, is listed under the person. A claim that is not OPEN, deferred, or in a closed period, an
 * amount not more than 0.00 and less than the claim's, or a user whose role may not open a claim is
 * refused, writing nothing. Responds with the original, then the new claim.
 */
public class SplitClaim {
    public void split(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimSplitRequest request, ClaimRepository claims, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup, ObjectResponse<List<ClaimResponse>> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        long newId = split(id, by, cid, request == null ? null : request.amount(), claims, periods, settings, audit, rollup);
        response.send(List.of(claims.find(id, cid), claims.find(id, newId)));
    }

    /** Split the amount off the claim as the split button does, returning the new claim's id. */
    static long split(String id, String by, long cid, String amount, ClaimRepository claims, PeriodRepository periods,
            SettingRepository settings, Audit audit, Rollup rollup) throws InvalidSheetException {
        settings.refuseViewer(id, by);
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        LocalDate date = LocalDate.parse(claim.date());
        periods.requireOpen(id, ClaimRepository.dueByOf(claim));
        if (!claim.status().equals("OPEN"))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be split.");
        LocalDate today = claims.today(id);
        if (claim.deferredOn(today))
            throw new InvalidSheetException("The claim is deferred until " + claim.deferredUntil() + ": it cannot be split.");
        if (!settings.allowed(id, "open", by))
            throw new InvalidSheetException("Your role may not open a claim, so it may not split one.");
        String raw = amount == null ? "" : amount.trim();
        if (!raw.matches("\\d+(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter the amount to split off with at most two decimals.");
        BigDecimal part = new BigDecimal(raw).setScale(2);
        BigDecimal whole = new BigDecimal(claim.amount()).setScale(2);
        if (part.signum() <= 0 || part.compareTo(whole) >= 0)
            throw new InvalidSheetException("Split off more than 0.00 and less than the claim's amount (" + claim.amount() + ").");
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        BigDecimal rest = whole.subtract(part);
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.splitOff(id, cid, whole, rest))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        long newId = claims.add(id, claim.personId(), part, date, claim.note());
        if (!claims.changeStatus(id, newId, List.of("DRAFT"), "OPEN"))
            throw new IllegalStateException("The new claim could not be opened.");
        claims.setOpenedBy(id, newId, by);
        ClaimResponse fresh = claims.find(id, newId);
        String number = ChangeClaimStatus.numberFor(id, fresh, claims, periods, settings);
        claims.setNumber(id, newId, number);
        claims.setSplitFrom(id, newId, claim.number());
        // The part split off carries the original's tags.
        if (!claim.tags().isEmpty()) claims.setTags(id, newId, claim.tags());
        // A split is judged by the original claim alone: the part split off is a late entry when it is.
        if (claim.lateEntry()) claims.markLateEntry(id, newId);
        audit.record("CLAIM_SPLIT sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + rest.toPlainString() + " date=" + claim.date()
                + (claim.number() == null ? "" : " number=" + claim.number())
                + " into=" + number);
        audit.record("CLAIM_OPENED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + part.toPlainString() + " date=" + claim.date() + " number=" + number);
        rollup.report(id, by, figuresBefore);
        claims.log(id, newId, "OPEN", by, today, rollup.dueText(id, newId));
        return newId;
    }
}
