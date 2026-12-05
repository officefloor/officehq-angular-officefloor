package net.officefloor.hq.app.plan;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimLog;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.PlannedClaim;
import net.officefloor.hq.app.holiday.HolidayRepository;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * For every plan on the sheet in the order they were added, makes a DRAFT claim with the plan's amount for every
 * plan date (the start, then every N days; or for a monthly plan its day in every month from the start's month,
 * on the month's last day when the month is shorter, dates before the start left out) up to the end and the sheet's today that has none yet, dated that day
 * with an empty note, by the claim form's rules: a date the form refuses is skipped and tried again next time.
 * How many were made goes on. A viewer, or an archived sheet, makes nothing: 0, nothing written, as the bulk actions.
 */
public class GeneratePlanClaims {
    public PlanGenerateResponse generate(@Val Sheet sheet, PlanRepository plans, PersonRepository people,
            ClaimRepository claims, SettingsRepository settings, HolidayRepository holidays, PeriodRepository periods,
            ClaimLog log, Audit audit, HttpServletRequest request,
            net.officefloor.hq.app.sheet.SheetRepository sheets) {
        String user = AuditLine.user(request);
        if (settings.isViewer(sheet.id(), user) || sheets.isArchived(sheet.id())) {
            return new PlanGenerateResponse(0);
        }
        plans.lockSheet(sheet.id());
        LocalDate today = sheet.todayDate();
        int made = 0;
        for (Plan plan : plans.list(sheet.id())) {
            LocalDate last = plan.end().isBefore(today) ? plan.end() : today;
            java.util.Set<LocalDate> done = plans.madeDates(plan.id());
            for (LocalDate d : plan.dates(last)) {
                if (done.contains(d)) continue;
                Person person = people.find(sheet.id(), plan.personId());
                if (person == null) break;
                Claim claim = PlannedClaim.add(sheet.id(), person, plan.amountCents(), d, user, claims, settings,
                        holidays, periods, log, people, audit);
                if (claim != null) {
                    plans.made(plan.id(), d, claim.id());
                    made++;
                }
            }
        }
        return new PlanGenerateResponse(made);
    }
}
