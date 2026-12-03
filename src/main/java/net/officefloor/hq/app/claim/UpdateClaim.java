package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}: change a claim, audit it and answer with it; saving releases
 * the editor's lock. Refused while another user holds the claim's lock.
 */
public class UpdateClaim {
    public void update(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimFields fields, ClaimStore store, PeriodStore periods, SheetStore sheets, PersonStore people,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ClaimLockStore locks, ObjectResponse<Claim> response)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        ClaimFields dated = fields.date() != null ? fields
                : fields.dated(sheets.today(sheet));
        Claim existing = store.find(sheet, id);
        String by = SignedInUser.name(user);
        String holder = locks.holder(sheet, id);
        if (holder != null && !holder.equals(by)) {
            throw new ClaimLockedException(holder);
        }
        if (existing != null && !ClaimStatus.DRAFT.equals(existing.status())) {
            throw new ClaimNotDraftException();
        }
        if (existing != null) {
            periods.refuseIfClosed(sheet, java.time.LocalDate.parse(existing.date()));
        }
        periods.refuseIfClosed(sheet, dated.date());
        if (existing != null) {
            people.refuseIfRetiredBefore(sheet, existing.personId(), dated.date());
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim updated = store.update(sheet, id, dated);
        if (updated == null) {
            throw new InvalidSheetRequestException(ClaimStore.NO_CLAIM);
        }
        locks.release(sheet, id, by);
        audit.record("CLAIM_EDITED sheet=" + sheet + " by=" + SignedInUser.name(user) + " person="
                + store.personName(sheet, updated.personId()) + " amount=" + updated.amount() + " date=" + updated.date()
                + (updated.number() != null ? " number=" + updated.number() : ""));
        rollup.report(sheet, SignedInUser.name(user), before);
        response.send(updated);
    }
}
