package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Plan;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** For every plan on the sheet, in the order they were added, make a DRAFT claim of the plan's amount,
 *  dated that day with an empty note, for each of its dates (the start, then every N days) up to its end
 *  and the sheet's today that it has made none for yet. Each is checked as the claim form checks an add
 *  (its due-by not in a closed period, not after the person's retirement): a date refused is skipped and
 *  tried again next time. Each claim made is written as CLAIM_ADDED (then LATE_ENTRY when it is one),
 *  then the figures the generate moved. */
public class GeneratePlans {

    public void generate(@Val Sheet sheet, PersonRepository people, ClaimRepository claims, PeriodRepository periods,
            RateRepository rates, StatementRepository statements, Audit audit, HttpServletRequest http,
            SheetRoleRepository roles, Out<GeneratePlansResult> resultOut) {
        String user = Audit.user(http);
        if (sheet.isArchived() || SheetRole.VIEWER.equals(roles.roleOf(sheet.getId(), user))) {
            resultOut.set(new GeneratePlansResult(0)); // like a bulk action: nothing made, nothing written
            return;
        }
        RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
        record Made(Person person, BigDecimal amount, LocalDate date, boolean late) {
        }
        List<Made> made = new ArrayList<>();
        for (Plan plan : sheet.getPlans()) {
            Person person = people.findByIdAndSheetId(plan.getPersonId(), sheet.getId()).orElse(null);
            if (person == null) {
                continue;
            }
            for (LocalDate date : plan.datesUpTo(sheet.getToday())) {
                if (plan.hasMade(date)) {
                    continue;
                }
                LocalDate dueBy = ClosedPeriods.dueByFor(person, sheet, date);
                try {
                    ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "added", dueBy);
                    RetiredPeople.refuseIfAfterRetirement(person, date);
                } catch (InvalidClaimException e) {
                    continue; // tried again next time
                }
                Claim claim = new Claim(sheet.getId(), person.getId(), plan.getAmount(), date, "", null);
                claim.setDueBy(dueBy);
                claim.setDueTerms(ClosedPeriods.termsFor(person, sheet, date));
                boolean late = ClosedPeriods.isLateEntry(periods, sheet.getId(), dueBy);
                claim.setLateEntry(late);
                ClaimLog.record(claim, sheet, person, rates, user);
                claims.save(claim);
                claims.flush(); // each claim takes its place in the list in the order made
                plan.markMade(date);
                made.add(new Made(person, plan.getAmount(), date, late));
            }
        }
        for (Made m : made) {
            String amount = m.amount().setScale(2).toPlainString();
            audit.change("CLAIM_ADDED", sheet.getId(), user, "person=" + m.person().getName(), "amount=" + amount,
                    "date=" + m.date());
            if (m.late()) {
                audit.change("LATE_ENTRY", sheet.getId(), user, "person=" + m.person().getName(),
                        "amount=" + amount, "date=" + m.date());
            }
        }
        RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
        resultOut.set(new GeneratePlansResult(made.size()));
    }
}
