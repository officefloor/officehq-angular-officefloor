package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/date: a steward re-dates an OPEN or PENDING claim, audits it
 * (CLAIM_REDATED ending old= new=, then the roll-up) and answers with it. Refused, writing nothing, for anyone
 * but a steward, a claim of another status, a date after the person's retirement, or a claim dated in a closed
 * period or a new date inside one.
 */
public class RedateClaim {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void redate(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody RedateRequest request, ClaimStore store, PeriodStore periods, PersonStore people,
            SettingsStore settings, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, Rollup rollup, ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can re-date a claim.");
        }
        String raw = request == null || request.date() == null ? "" : request.date().trim();
        Claim after = redate(sheet, id, raw, by, store, periods, people, audit, rollup);
        response.send(after);
    }

    /**
     * Re-date one claim as the row's re-date does (the caller has checked the user may): refused, writing
     * nothing, for a blank or bad date, no such claim, a claim not OPEN or PENDING, one dated in a closed
     * period, or a date after the person's retirement. Audits CLAIM_REDATED then the roll-up.
     */
    static Claim redate(String sheet, long id, String raw, String by, ClaimStore store, PeriodStore periods,
            PersonStore people, Audit audit, Rollup rollup) throws InvalidSheetRequestException {
        if (raw.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the claim's new date.");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(raw, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
        }
        Claim existing = store.find(sheet, id);
        if (existing == null) {
            throw new InvalidSheetRequestException(ClaimStore.NO_CLAIM);
        }
        if (!ClaimStatus.open(existing.status())) {
            throw new InvalidSheetRequestException("Only an open or pending claim can be re-dated.");
        }
        periods.refuseIfClosed(sheet, LocalDate.parse(existing.dueBy()));
        people.refuseIfRetiredBefore(sheet, existing.personId(), date);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        ClaimStore.Redated redated = store.redate(sheet, id, date);
        Claim after = redated.after();
        audit.record("CLAIM_REDATED sheet=" + sheet + " by=" + by + " person="
                + store.personName(sheet, after.personId()) + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : "") + " old=" + redated.before().date()
                + " new=" + after.date());
        rollup.report(sheet, by, before);
        return after;
    }
}
