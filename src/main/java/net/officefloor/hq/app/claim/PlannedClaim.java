package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.holiday.HolidayRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;

/**
 * Adds a DRAFT claim made by a plan exactly as the claim form adds one dated that day with an empty note: refused
 * (nothing written, null returned) when its due-by — the date plus the terms of the person's grade on it — is in a
 * closed period or the date is after the person's retirement; otherwise added and audited (CLAIM_ADDED, then
 * LATE_ENTRY for a late entry).
 */
public final class PlannedClaim {
    private PlannedClaim() {
    }

    public static Claim add(String sheetId, Person person, long amountCents, LocalDate date, String user,
            ClaimRepository repository, SettingsRepository settings, HolidayRepository holidays,
            PeriodRepository periods, ClaimLog log, PersonRepository people, Audit audit) {
        int terms = person.termsForNewClaim(settings);
        LocalDate dueBy = holidays.dueBy(sheetId, date, terms);
        try {
            ClosedPeriodGuard.check(sheetId, dueBy, periods);
            RetirementGuard.check(person, date);
        } catch (ClaimInClosedPeriodException | ClaimAfterRetirementException e) {
            return null;
        }
        Claim claim = repository.insertEntry(sheetId, person.id(), amountCents, date, "", null, dueBy, terms);
        log.record(claim, user);
        ClaimAudit.recordAdded(audit, claim, user, people);
        if (claim.lateEntry()) {
            ClaimAudit.record(audit, "LATE_ENTRY", claim, user, people);
        }
        return claim;
    }
}
