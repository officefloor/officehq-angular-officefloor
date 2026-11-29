package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Save an edited claim (amount, date, note). A refused save writes nothing. */
public class SaveClaim {
    public void save(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimRequest request, SheetRepository sheets, ClaimRepository claims, PeriodRepository periods, PersonRepository people, Audit audit, Rollup rollup,
            net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        Long personId = claims.personOf(id, cid);
        if (personId == null) throw new InvalidSheetException("No such claim.");
        // A claim with lines has the sum of its lines as its amount: left blank it keeps it, another is refused.
        BigDecimal linesTotal = claims.linesTotal(id, cid);
        BigDecimal amount;
        if (linesTotal != null && (request == null || request.amount() == null || request.amount().isBlank())) {
            amount = linesTotal;
        } else {
            amount = ClaimFields.amount(request);
            if (linesTotal != null && amount.compareTo(linesTotal) != 0)
                throw new InvalidSheetException("The claim has lines: its amount is their total, " + linesTotal.toPlainString() + ".");
        }
        LocalDate date = ClaimFields.date(request, today);
        String note = ClaimFields.note(request);
        String corrects = ClaimFields.corrects(request, amount, id, personId, claims, cid);
        String ref = ClaimFields.ref(request == null ? null : request.ref(), id, cid, claims);
        java.util.List<String> tags = ClaimFields.tags(request == null ? null : request.tags());
        ClaimResponse current = claims.find(id, cid);
        if (current == null) throw new InvalidSheetException("No such claim.");
        // Only a draft can be edited; to change an open claim, void it and add a new one.
        if (!"DRAFT".equals(current.status()))
            throw new InvalidSheetException("A " + current.status() + " claim cannot be edited; void it and add a new one.");
        // Another user's open editor locks the claim.
        if (current.lockedBy() != null && !current.lockedBy().equals(by))
            throw new InvalidSheetException("The claim is being edited by " + current.lockedBy() + ".");
        periods.requireOpen(id, ClaimRepository.dueByOf(current));
        people.requireNotRetiredOn(id, personId, date);
        String personName = claims.personName(id, personId);
        if (personName == null) throw new InvalidSheetException("No such person.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.updateDraft(id, cid, amount, date, note, corrects))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        // A re-dated draft's due-by is fixed again from its new date (one a steward set stays as set).
        if (!date.toString().equals(current.date()) && !claims.dueBySet(id, cid))
            claims.setDueBy(id, cid, claims.dueByFor(id, personId, date));
        claims.setRef(id, cid, ref);
        claims.setEditedBy(id, cid, by);
        claims.setTags(id, cid, tags);
        claims.unlock(id, cid, by);
        audit.record("CLAIM_EDITED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + amount.toPlainString() + " date=" + date);
        rollup.report(id, by, figuresBefore);
        ClaimResponse saved = claims.find(id, cid);
        response.send(saved != null ? saved
                : new ClaimResponse(cid, personId, amount.toPlainString(), date.toString(), note, "DRAFT", null, null, null, corrects));
    }
}
