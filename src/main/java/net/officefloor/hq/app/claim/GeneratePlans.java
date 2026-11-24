package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** For every plan on the sheet, in the order they were added, make a DRAFT claim of the plan's amount,
 *  dated that day with an empty note, for each of its dates (the start, then every N days) up to its end
 *  and the sheet's today that it has made none for yet. Each is checked as the claim form checks an add
 *  (its due-by not in a closed period, not after the person's retirement): a date refused is skipped and
 *  tried again next time. Each claim made is written as CLAIM_ADDED (then LATE_ENTRY when it is one),
 *  then the figures the generate moved. A plan naming a descendant sheet makes its claims there instead,
 *  for the person of the same name on it (none when there is none), by that sheet's rules and written in
 *  its audit; the plan still counts what it made. */
public class GeneratePlans {

    public void generate(@Val Sheet sheet, PersonRepository people, ClaimRepository claims, PeriodRepository periods,
            RateRepository rates, StatementRepository statements, Audit audit, HttpServletRequest http,
            SheetRoleRepository roles, SheetRepository sheets, Out<GeneratePlansResult> resultOut) {
        String user = Audit.user(http);
        if (sheet.isArchived() || SheetRole.VIEWER.equals(roles.roleOf(sheet.getId(), user))) {
            resultOut.set(new GeneratePlansResult(0)); // like a bulk action: nothing made, nothing written
            return;
        }
        // the sheets claims are made on, this one first, each with its figures before the generate
        Map<String, Sheet> onSheets = new LinkedHashMap<>();
        Map<String, RollupSnapshot> before = new LinkedHashMap<>();
        onSheets.put(sheet.getId(), sheet);
        before.put(sheet.getId(), RollupSnapshot.of(sheet, people, claims, rates, statements));
        record Made(Sheet on, Person person, BigDecimal amount, LocalDate date, boolean late) {
        }
        List<Made> made = new ArrayList<>();
        for (Plan plan : sheet.getPlans()) {
            Person person = people.findByIdAndSheetId(plan.getPersonId(), sheet.getId()).orElse(null);
            if (person == null) {
                continue;
            }
            Sheet on = sheet;
            if (plan.getTarget() != null) {
                // a plan naming a descendant makes its claims there, for the person of the same name
                on = onSheets.get(plan.getTarget());
                if (on == null) {
                    on = sheets.findById(plan.getTarget()).orElse(null);
                    if (on == null || on.isArchived()) {
                        continue;
                    }
                    onSheets.put(on.getId(), on);
                    before.put(on.getId(), RollupSnapshot.of(on, people, claims, rates, statements));
                }
                person = people.findBySheetIdAndNameKey(on.getId(), Person.nameKey(person.getName())).orElse(null);
                if (person == null) {
                    continue;
                }
            }
            for (LocalDate date : plan.datesUpTo(sheet.getToday())) {
                if (plan.hasMade(date)) {
                    continue;
                }
                LocalDate dueBy = ClosedPeriods.dueByFor(person, on, date);
                try {
                    ClosedPeriods.refuseIfClosed(periods, on.getId(), "added", dueBy);
                    RetiredPeople.refuseIfAfterRetirement(person, date);
                } catch (InvalidClaimException e) {
                    continue; // tried again next time
                }
                Claim claim = new Claim(on.getId(), person.getId(), plan.getAmount(), date, "", null);
                claim.setDueBy(dueBy);
                claim.setDueTerms(ClosedPeriods.termsFor(person, on, date));
                boolean late = ClosedPeriods.isLateEntry(periods, on.getId(), dueBy);
                claim.setLateEntry(late);
                claim.setPlan(sheet.getId(), plan.getSeq());
                ClaimLog.record(claim, on, person, rates, user);
                claims.save(claim);
                claims.flush(); // each claim takes its place in the list in the order made
                plan.markMade(date);
                made.add(new Made(on, person, plan.getAmount(), date, late));
            }
        }
        for (Made m : made) {
            String amount = m.amount().setScale(2).toPlainString();
            audit.change("CLAIM_ADDED", m.on().getId(), user, "person=" + m.person().getName(), "amount=" + amount,
                    "date=" + m.date());
            if (m.late()) {
                audit.change("LATE_ENTRY", m.on().getId(), user, "person=" + m.person().getName(),
                        "amount=" + amount, "date=" + m.date());
            }
        }
        for (Sheet on : onSheets.values()) {
            RollupLines.record(before.get(on.getId()), RollupSnapshot.of(on, people, claims, rates, statements), on,
                    audit, user);
        }
        resultOut.set(new GeneratePlansResult(made.size()));
    }
}
