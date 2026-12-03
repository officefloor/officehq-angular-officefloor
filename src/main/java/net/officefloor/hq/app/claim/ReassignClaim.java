package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/person: a user the permission matrix allows (stewards by default) moves a DRAFT, OPEN or PENDING claim to
 * another person on the sheet, audits it (CLAIM_REASSIGNED, then the roll-up) and answers with it. The claim
 * keeps its date, takes the next number in its sequence (a draft has none), loses any figure a statement bound it to and is listed first under its new
 * person. Refused, writing nothing, for a role the permission matrix does not allow, a settled or voided claim, or a claim dated
 * in a closed period, or a claim dated after the date the person it goes to is retired from.
 */
public class ReassignClaim {
    public void reassign(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ReassignRequest request, ClaimStore store, PeriodStore periods, SettingsStore settings,
            net.officefloor.hq.app.person.PersonStore people,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        if (request == null || request.personId() == null) {
            throw new InvalidSheetRequestException("Choose the person to move the claim to.");
        }
        if (!settings.allowed(sheet, by, "reassign")) {
            throw new InvalidSheetRequestException("Your role (" + settings.role(sheet, by)
                    + ") may not move a claim to another person.");
        }
        Claim after = moveOne(sheet, by, id, request.personId(), false, store, periods, people, audit, rollup);
        response.send(after);
    }

    /**
     * Move one claim by the rules of moving a claim (the caller has checked the user may): refused, writing
     * nothing, for a claim dated in a closed period, one not DRAFT, OPEN or PENDING, or one dated after the
     * person it goes to is retired from. Audits CLAIM_REASSIGNED and the roll-up; answers with the claim.
     */
    static Claim moveOne(String sheet, String by, long id, long toPersonId, boolean samePerson, ClaimStore store,
            PeriodStore periods, net.officefloor.hq.app.person.PersonStore people, Audit audit, Rollup rollup)
            throws InvalidSheetRequestException {
        Claim existing = store.find(sheet, id);
        if (existing != null) {
            periods.refuseIfClosed(sheet, java.time.LocalDate.parse(existing.dueBy()));
            people.refuseIfRetiredBefore(sheet, toPersonId, java.time.LocalDate.parse(existing.date()));
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        ClaimStore.Moved moved = store.move(sheet, id, toPersonId, samePerson);
        Claim after = moved.after();
        String from = store.personName(sheet, moved.before().personId());
        String to = store.personName(sheet, after.personId());
        audit.record("CLAIM_REASSIGNED sheet=" + sheet + " by=" + by + " person=" + to + " amount=" + after.amount()
                + " date=" + after.date() + (after.number() != null ? " number=" + after.number() : "") + " from="
                + from + " to=" + to);
        rollup.report(sheet, by, before);
        return after;
    }
}
