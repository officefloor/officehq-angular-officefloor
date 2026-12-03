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
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/resettle: a steward re-settles a SETTLED claim, freezing it again
 * at the figure it would have today as an open claim bound by no statement, audits it (CLAIM_RESETTLED with
 * old= and new= figures, then the roll-up) and answers with it. Refused, writing nothing, for anyone but a
 * steward, a claim of any other status, or a claim dated in a closed period.
 */
public class ResettleClaim {
    public void resettle(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            ClaimStore store, PeriodStore periods, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            net.officefloor.hq.app.person.WatchStore watches,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can re-settle a claim.");
        }
        Claim existing = store.find(sheet, id);
        if (existing != null) {
            periods.refuseIfClosed(sheet, java.time.LocalDate.parse(existing.dueBy()));
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        ClaimStore.Resettled resettled = store.resettle(sheet, id, by);
        Claim after = resettled.after();
        String old = resettled.before().due();
        String person = store.personName(sheet, after.personId());
        audit.record("CLAIM_RESETTLED sheet=" + sheet + " by=" + by + " person="
                + person + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : "")
                + " old=" + (old != null ? old : "n/a") + " new=" + (after.due() != null ? after.due() : "n/a"));
        Notify.watchers(audit, watches, sheet, by, person, after);
        rollup.report(sheet, by, before);
        response.send(after);
    }
}
