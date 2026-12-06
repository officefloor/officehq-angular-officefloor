package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Splits an amount (more than 0.00 and less than the claim's amount) off an OPEN claim: the claim keeps the rest
 * and loses any figure a statement bound it to; a new OPEN claim with the split-off amount, the same date and note,
 * no number (it takes one when settled), opened by the signed-in user and due by its date plus the terms in force on it, is listed under
 * the person, split from the original's number, carrying the original's tags, a late entry when the original is (a split is judged by the original
 * claim alone; the split-off part does not count against the sheet's maximum of open claims per person). Refused, changing nothing, for a claim that is not OPEN or is
 * deferred, an amount out of range, or a user whose role may not open a claim. The split goes on.
 */
public class SplitClaim {
    public ClaimSplit apply(@Val Claim claim, @Val ValidSplit body, ClaimRepository repository,
            PersonRepository people, SheetRepository sheets, SettingsRepository settings, PeriodRepository periods,
            HttpServletRequest request, net.officefloor.hq.app.holiday.HolidayRepository holidays) throws InvalidClaimStatusException, InvalidClaimException {
        return split(claim, body.amountCents(), AuditLine.user(request), repository, people, sheets, settings,
                periods, holidays);
    }

    /** Splits the amount off the claim as the user; refused (as above) when not allowed. */
    static ClaimSplit split(Claim claim, long part, String user, ClaimRepository repository,
            PersonRepository people, SheetRepository sheets, SettingsRepository settings, PeriodRepository periods,
            net.officefloor.hq.app.holiday.HolidayRepository holidays) throws InvalidClaimStatusException, InvalidClaimException {
        if (!settings.allowed(claim.sheetId(), user, "open")) {
            throw new InvalidClaimStatusException("Your role may not open a claim, so it may not split one.");
        }
        if (claim.status() != ClaimStatus.OPEN) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be split.");
        }
        if (claim.deferredOn(sheets.today(claim.sheetId()))) {
            throw new InvalidClaimStatusException("A deferred claim cannot be split.");
        }
        if (part <= 0 || part >= claim.amountCents()) {
            throw new InvalidClaimException("The amount split off must be more than 0.00 and less than "
                    + Claim.money(claim.amountCents()) + ".");
        }
        if (!repository.splitOff(claim, part)) {
            throw new InvalidClaimStatusException("The claim changed meanwhile; it was not split.");
        }
        Claim original = claim.withAmountUnbound(claim.amountCents() - part);
        Person person = people.find(claim.sheetId(), claim.personId());
        LocalDate date = claim.date();
        int terms = person.termsForNewClaim(settings);
        LocalDate dueBy = holidays.dueBy(claim.sheetId(), date, terms);
        Claim added = repository.insert(claim.sheetId(), claim.personId(), part, date, claim.note(), null, dueBy,
                claim.lateEntry(), terms);
        Claim opened = OpenClaim.open(added, repository, user, sheets, settings, periods, false);
        repository.setSplitFrom(opened.id(), claim.number());
        if (claim.tags() != null) repository.setTags(opened, claim.tags());
        return new ClaimSplit(original, new Claim(opened.id(), opened.sheetId(), opened.personId(),
                opened.amountCents(), opened.date(), opened.note(), opened.status(), opened.number(),
                opened.settledDueCents(), opened.openedBy(), opened.stated(), opened.statedDueCents(),
                opened.corrects(), opened.dueBy(), opened.deferredUntil(), opened.proofs(), claim.number(), opened.lateEntry(), opened.remindedOn(), opened.ref(), claim.tags(), opened.mark()));
    }
}
