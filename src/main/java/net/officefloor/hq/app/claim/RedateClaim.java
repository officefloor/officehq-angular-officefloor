package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;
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
 * statement stays bound; its period follows the new date, and with per-period numbering on, a claim
 * whose period changes takes the next number of its new period's sequence (its old one is never used
 * again). A date after its person's retirement, a claim in a closed period or a new date inside one, or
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
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can re-date a claim.");
        if (!java.util.List.of("OPEN", "PENDING").contains(claim.status()))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be re-dated.");
        String raw = request == null || request.date() == null ? "" : request.date().trim();
        LocalDate date;
        try {
            date = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter the claim's new date as yyyy-mm-dd.");
        }
        LocalDate old = LocalDate.parse(claim.date());
        periods.requireOpen(id, old, date);
        people.requireNotRetiredOn(id, claim.personId(), date);
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.redate(id, cid, old, date))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        String number = claim.number();
        LocalDate numberingFrom = settings.periodNumberingFrom(id);
        LocalDate today = claims.today(id);
        boolean periodNumbering = numberingFrom != null && today != null && !today.isBefore(numberingFrom);
        if (periodNumbering && !Objects.equals(periods.containing(id, old), periods.containing(id, date))) {
            number = claims.nextPeriodNumber(id, periods.containing(id, date));
            claims.setNumber(id, cid, number);
        }
        audit.record("CLAIM_REDATED sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + date
                + (number == null ? "" : " number=" + number)
                + " old=" + old + " new=" + date);
        rollup.report(id, by, figuresBefore);
        response.send(claims.find(id, cid));
    }
}
