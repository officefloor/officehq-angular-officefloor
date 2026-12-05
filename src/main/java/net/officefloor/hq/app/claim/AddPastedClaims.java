package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Adds a DRAFT claim per checked line, in order, exactly as the claim form adds one (due by its date plus the
 * terms of the person's grade on that date), auditing each (CLAIM_ADDED); how many were added goes on.
 */
public class AddPastedClaims {
    public ClaimPasteResponse add(@Val PastedClaims pasted, @Val Sheet sheet, ClaimRepository repository,
            SettingsRepository settings, HttpServletRequest request, ClaimLog log, PersonRepository people,
            Audit audit, net.officefloor.hq.app.holiday.HolidayRepository holidays) {
        String user = AuditLine.user(request);
        for (PastedClaim line : pasted.lines()) {
            ValidClaim valid = line.claim();
            Person person = line.person();
            LocalDate date = valid.dateOr(settings.newClaimDate(sheet));
            int terms = person.termsOn(settings, date);
            LocalDate dueBy = holidays.dueBy(sheet.id(), date, terms);
            Claim claim = repository.insertEntry(sheet.id(), person.id(), valid.amountCents(), date, valid.note(),
                    valid.corrects(), dueBy, terms);
            if (valid.ref() != null) claim = repository.setRef(claim, valid.ref());
            log.record(claim, user);
            ClaimAudit.recordAdded(audit, claim, user, people);
            if (claim.lateEntry()) {
                ClaimAudit.record(audit, "LATE_ENTRY", claim, user, people);
            }
        }
        return new ClaimPasteResponse(pasted.lines().size());
    }
}
