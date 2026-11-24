package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Split an amount off an OPEN claim (more than 0.00, less than its amount): the claim keeps the rest
 *  and loses any figure a statement bound it to; a new OPEN claim of the split-off amount, with the
 *  same person, date and note, takes the sheet's next number, is opened by the user and has its
 *  due-by fixed now from the terms in force on its date; it records the original's number as the
 *  one it was split from; it is a late entry when its due-by falls in a soft-closed period. A claim not
 *  OPEN, deferred, or whose due-by falls in a closed period is refused (judged by the original alone), and so
 *  is a user whose role may not open a claim; nothing is written then. */
public class ApplySplit {

    public void apply(@Val SplitAmount amount, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PersonRepository people, RateRepository rates, PeriodRepository periods, SheetRoleRepository roles,
            ClaimNumbering numbering, HttpServletRequest http, Out<SplitClaim> splitOut) throws InvalidClaimException {
        String user = Audit.user(http);
        refuse(amount, claim, sheet, periods, roles, user);
        splitOut.set(new SplitClaim(split(amount, claim, sheet, repository, people, rates, periods, numbering, user)));
    }

    /** Refuse the split by {@code user}, changing nothing. */
    static void refuse(SplitAmount amount, Claim claim, Sheet sheet, PeriodRepository periods,
            SheetRoleRepository roles, String user) throws InvalidClaimException {
        ClaimStatus status = claim.getStatus();
        if (status != ClaimStatus.OPEN) {
            throw new InvalidClaimException("A " + status + " claim cannot be split.");
        }
        if (claim.isDeferredOn(sheet.getToday())) {
            throw new InvalidClaimException("A claim deferred until " + claim.getDeferredUntil()
                    + " cannot be split.");
        }
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "split", ClaimResponse.dueBy(claim, sheet));
        String role = roles.roleOf(sheet.getId(), user);
        if (!sheet.allows("open", role)) {
            throw new InvalidClaimException("A " + role + " may not open a claim on this sheet, so cannot split one.");
        }
        if (amount.value().compareTo(claim.getAmount()) >= 0) {
            throw new InvalidClaimException("The amount split off must be less than the claim's amount ("
                    + claim.getAmount().setScale(2).toPlainString() + ").");
        }
    }

    /** Make the (already checked) split by {@code user}: the new claim. */
    static Claim split(SplitAmount amount, Claim claim, Sheet sheet, ClaimRepository repository,
            PersonRepository people, RateRepository rates, PeriodRepository periods, ClaimNumbering numbering,
            String user) {
        Person person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).orElse(null);
        claim.setAmount(claim.getAmount().subtract(amount.value()).setScale(2));
        claim.unbind();
        repository.save(claim);

        LocalDate date = claim.getDate();
        Claim split = new Claim(sheet.getId(), claim.getPersonId(), amount.value(), date, claim.getNote(), null);
        split.setDueBy(ClosedPeriods.dueByFor(person, sheet, date));
        split.setDueTerms(ClosedPeriods.termsFor(person, sheet, date));
        split.setLateEntry(ClosedPeriods.isLateEntry(periods, sheet.getId(), split.getDueBy()));
        split.setNumber(numbering.next(sheet, split.getDueBy()));
        split.setOpenedBy(user);
        split.setStatus(ClaimStatus.OPEN);
        split.setSplitFrom(claim.getNumber());
        split.setTags(claim.getTags());
        ClaimLog.record(split, sheet, person, rates, user);
        repository.save(split);
        return split;
    }
}
