package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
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
 * A steward re-dates an OPEN or PENDING claim. Its due-by stays as it was fixed and a figure bound by a
 * statement stays bound; its period (the one containing its due-by) and number stay too. A date after
 * its person's retirement, a claim whose due-by falls in a closed period, or
 * anyone but a steward, is refused, writing nothing.
 */
public class RedateClaim {
    public void redate(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimRedateRequest request, ClaimRepository claims, PeriodRepository periods,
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
        apply(id, by, cid, request == null ? null : request.date(), claims, periods, people, settings, audit, rollup);
        response.send(claims.find(id, cid));
    }

    /**
     * Re-date one claim by the rules above, writing CLAIM_REDATED and the rollup lines; throws, writing
     * nothing, when it is refused. Shared by the row's re-date and the bulk re-date.
     */
    static void apply(String id, String by, long cid, String rawDate, ClaimRepository claims,
            PeriodRepository periods, PersonRepository people, SettingRepository settings, Audit audit,
            Rollup rollup) throws InvalidSheetException {
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can re-date a claim.");
        if (!java.util.List.of("OPEN", "PENDING").contains(claim.status()))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be re-dated.");
        String raw = rawDate == null ? "" : rawDate.trim();
        LocalDate date;
        try {
            date = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter the claim's new date as yyyy-mm-dd.");
        }
        LocalDate old = LocalDate.parse(claim.date());
        periods.requireOpen(id, ClaimRepository.dueByOf(claim));
        people.requireNotRetiredOn(id, claim.personId(), date);
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.redate(id, cid, old, date))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        // Its due-by, and so its period and number, stay as they were.
        String number = claim.number();
        audit.record("CLAIM_REDATED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + date
                + (number == null ? "" : " number=" + number)
                + " old=" + old + " new=" + date);
        rollup.report(id, by, figuresBefore);
    }
}
