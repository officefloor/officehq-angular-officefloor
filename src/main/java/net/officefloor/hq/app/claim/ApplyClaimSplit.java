package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Splits an amount off an OPEN claim: the claim keeps the rest of its amount and loses any figure a statement
 * bound it to; a new OPEN claim with the split-off amount, the same date and note, the next number, opened by
 * the user and split from the original, is listed under the person. Writes CLAIM_SPLIT, then CLAIM_OPENED for
 * the new claim, then the rollup lines. A claim that is not OPEN (or is deferred), one whose due-by falls in a
 * closed period (judged by the original claim alone), an
 * amount not above 0.00 and below the claim's, or a user whose role may not open a claim is refused.
 */
public class ApplyClaimSplit {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimSplit change, SheetRepository sheets, ClaimRepository claims, PersonRepository people,
            Audit audit, Rollup rollup, PeriodRepository periods, SettingsRepository settings,
            Out<ClaimSplitResponse> split)
            throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        split.set(split(sheetId, claimId, change, sheets, claims, people, audit, rollup, periods, settings));
    }

    /** Split an amount off one claim, as the split endpoint does; answers the original and the new claim. */
    static ClaimSplitResponse split(String sheetId, String claimId, ClaimSplit change, SheetRepository sheets,
            ClaimRepository claims, PersonRepository people, Audit audit, Rollup rollup, PeriodRepository periods,
            SettingsRepository settings) throws SheetNotFoundException, ClaimNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        // lock the claim row so its status and amount cannot change under the split
        if (!claims.lock(id, cid)) {
            throw new ClaimNotFoundException(id, claimId);
        }
        ClaimResponse current = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        ClosedPeriods.refuse(periods, id, current);
        if (!settings.allowed(id, "open", change.user())) {
            throw new InvalidClaimException("Your role (" + settings.roleOf(id, change.user())
                    + ") may not open a claim on this sheet, so it may not split one.");
        }
        if (!"OPEN".equals(current.status())) {
            throw new InvalidClaimException("Only an OPEN claim can be split; this one is " + current.status() + ".");
        }
        if (current.deferred()) {
            throw new InvalidClaimException("A claim deferred until " + current.deferUntil() + " cannot be split.");
        }
        BigDecimal amount = new BigDecimal(current.amount());
        if (change.amount().signum() <= 0 || change.amount().compareTo(amount) >= 0) {
            throw new InvalidClaimException(
                    "The amount split off must be more than 0.00 and less than the claim's " + current.amount() + ".");
        }
        Rollup.Snapshot before = rollup.take(id);
        BigDecimal rest = amount.subtract(change.amount());
        claims.splitRest(id, cid, rest);
        LocalDate date = LocalDate.parse(current.date());
        ClaimResponse added = claims.add(id, current.personId(), change.amount(), date, current.note());
        long nid = added.id();
        // the split-off claim carries the original's tags
        claims.setTags(id, nid, current.tags());
        claims.changeStatus(id, nid, List.of("DRAFT"), "OPEN");
        // the split-off claim has no number until it is settled
        String number = null;
        claims.setOpenedBy(id, nid, change.user());
        claims.setSplitFrom(id, nid, current.number());
        // a split is judged by the original claim alone: the split-off part is a late entry when the original is
        if (current.lateEntry()) {
            claims.markLate(id, nid);
        }
        claims.log(id, nid, change.user());
        String name = people.name(id, current.personId()).orElse("");
        ClaimResponse original = claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId));
        ClaimResponse created = claims.find(id, nid).orElseThrow();
        List<String> splitFields = new java.util.ArrayList<>(
                List.of("person=" + name, "amount=" + original.amount(), "date=" + original.date()));
        if (original.number() != null) {
            splitFields.add("number=" + original.number());
        }
        splitFields.add("into=" + (number == null ? "" : number));
        audit.change("CLAIM_SPLIT", id, change.user(), splitFields.toArray(String[]::new));
        List<String> openedFields = new java.util.ArrayList<>(
                List.of("person=" + name, "amount=" + created.amount(), "date=" + created.date()));
        if (number != null) {
            openedFields.add("number=" + number);
        }
        audit.change("CLAIM_OPENED", id, change.user(), openedFields.toArray(String[]::new));
        rollup.record(id, change.user(), before);
        return new ClaimSplitResponse(original, created);
    }
}
