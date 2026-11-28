package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A steward moves a DRAFT, OPEN or PENDING claim to another person on the sheet. It keeps its date; a
 * numbered claim takes the next number in the sequence it would be numbered in (the sheet's, or its
 * period's under per-period numbering) and its old number is never reused; a draft gets none. It
 * loses any figure a statement bound it to (live again until its new person's next statement) and is
 * listed as its new person's newest claim. A settled or voided claim cannot move. A refused move
 * writes nothing.
 */
public class ReassignClaim {
    public void reassign(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimReassignRequest request, ClaimRepository claims, PeriodRepository periods,
            PersonRepository people, SettingRepository settings, Audit audit, Rollup rollup,
            ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        apply(id, by, cid, request == null ? null : request.personId(), true, claims, periods, people, settings,
                audit, rollup);
        response.send(claims.find(id, cid));
    }

    /**
     * Move one claim by the rules above, writing its CLAIM_REASSIGNED and rollup lines; throws (having
     * written nothing) when it cannot move. {@code refuseSame} refuses a move to the claim's own person.
     */
    static void apply(String id, String by, long cid, Long toId, boolean refuseSame, ClaimRepository claims,
            PeriodRepository periods, PersonRepository people, SettingRepository settings, Audit audit,
            Rollup rollup) throws InvalidSheetException {
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        if (!settings.allowed(id, "reassign", by))
            throw new InvalidSheetException("Your role may not move a claim to another person.");
        if (!java.util.List.of("DRAFT", "OPEN", "PENDING").contains(claim.status()))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be moved.");
        if (claim.isCorrection())
            throw new InvalidSheetException("A correction stays with the person whose claim it corrects.");
        String toName = toId == null ? null : claims.personName(id, toId);
        if (toName == null) throw new InvalidSheetException("Choose the person to move the claim to.");
        if (refuseSame && toId == claim.personId()) throw new InvalidSheetException("The claim is already this person's.");
        String fromName = claims.personName(id, claim.personId());
        if (fromName == null) throw new InvalidSheetException("No such person.");
        LocalDate date = LocalDate.parse(claim.date());
        periods.requireOpen(id, ClaimRepository.dueByOf(claim));
        people.requireNotRetiredOn(id, toId, date);
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.reassign(id, cid, claim.personId(), toId))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        // A numbered claim takes the next number in the sequence it would be numbered in now; its old
        // number is never used again. A draft has no number and gets none.
        String number = claim.number();
        if (number != null) {
            number = ChangeClaimStatus.numberFor(id, claim, claims, periods, settings);
            claims.setNumber(id, cid, number);
        }
        audit.record("CLAIM_REASSIGNED sheet=" + id + " by=" + by + " person=" + toName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (number == null ? "" : " number=" + number)
                + " from=" + fromName + " to=" + toName);
        rollup.report(id, by, figuresBefore);
    }
}
