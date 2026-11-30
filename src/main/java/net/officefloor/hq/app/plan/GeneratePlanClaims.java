package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.claim.ClaimChecks;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.ValidClaim;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * For every plan on the sheet, in the order they were added, makes a draft claim of the plan's amount,
 * dated that day with an empty note, for every plan date (the start, then every N days; or the day of every month from the start's month) up to the end
 * and the sheet's today that the plan has made none for yet. Each claim is held to the claim form's
 * rules: a date the form refuses is skipped, and tried again by the next generate. A plan date inside one of
 * the plan's pauses is skipped for good. A viewer's generate makes nothing. A plan naming one of the sheet's
 * descendants makes its claims on that sheet, for the person there of the same name (none when there is
 * no such person), by that sheet's rules; the plan's dates still run to this sheet's today.
 */
public class GeneratePlanClaims {
    public void generate(@Val ValidGenerate request, PlanRepository plans, ClaimRepository claims,
            PeriodRepository periods, net.officefloor.hq.app.setting.SettingRepository settings,
            Out<GeneratedClaims> generated) throws InvalidPlanException {
        plans.lockSheet(request.sheetId());
        LocalDate today = plans.today(request.sheetId());
        List<GeneratedClaims.Made> made = new ArrayList<>();
        // A viewer can change nothing: their generate makes no claim at all, so it shows 0.
        if (settings.isViewer(request.sheetId(), request.user())) {
            generated.set(new GeneratedClaims(List.of()));
            return;
        }
        for (Plan plan : plans.list(request.sheetId())) {
            String on = plan.target() != null ? plan.target() : request.sheetId();
            long personId = plan.personId();
            if (plan.target() != null) {
                String name = claims.personName(request.sheetId(), plan.personId());
                Long there = name == null || !plans.sheetExists(on) ? null : plans.personNamed(on, name);
                if (there == null) continue;
                personId = there;
                // a viewer on that sheet, or that sheet archived, can make nothing there
                if (settings.isViewer(on, request.user()) || settings.isArchived(on)) continue;
            }
            var done = plans.madeDates(plan.id());
            LocalDate last = plan.end().isBefore(today) ? plan.end() : today;
            for (LocalDate day : plan.dates(last)) {
                if (done.contains(day)) continue;
                ValidClaim claim;
                try {
                    claim = ClaimChecks.check(on, new ClaimRequest(request.user(),
                            plan.amount().toPlainString(), day.toString(), "", "", "", ""), claims);
                    if (!claims.personOnSheet(on, personId)) continue;
                    ClaimChecks.refuseOn(periods, claims, on, personId, day);
                } catch (InvalidClaimException e) {
                    continue;
                }
                // A viewer, or anyone on an archived sheet, may make nothing: refused before the first write.
                net.officefloor.hq.app.setting.ViewerGuard.refuse(settings, request.sheetId(), request.user(), InvalidPlanException::new);
                var added = claims.insert(on, personId, claim.amount(), day, claim.note(),
                        claim.user(), null, null, null);
                claims.log(added, claim.user());
                plans.made(request.sheetId(), plan.id(), day, added.id());
                made.add(new GeneratedClaims.Made(claim, added));
            }
        }
        generated.set(new GeneratedClaims(List.copyOf(made)));
    }
}
