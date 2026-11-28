package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Change a plan's amount on the sheet's today: claims generated from then on take the new amount, claims
 * already generated that are still DRAFT take the new amount too, each as the claim form would edit it (a draft
 * the form would refuse is left as it is); claims in any other status keep theirs. A bad amount is refused and
 * writes nothing.
 */
public class ChangePlanAmount {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("planId") long planId,
            @RequestBody PlanAmountRequest request, SheetRepository sheets, SettingRepository settings,
            ClaimRepository claims, PlanRepository plans, PeriodRepository periods, PersonRepository people,
            Rollup rollup, Audit audit, ObjectResponse<List<PlanResponse>> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        plans.lockSheet(id);
        PlanResponse plan = plans.list(id).stream().filter(p -> p.id() == planId).findFirst().orElse(null);
        if (plan == null) throw new InvalidSheetException("No such plan.");
        BigDecimal amount = amount(request.amount());
        String personName = claims.personName(id, plan.personId());
        plans.changeAmount(id, planId, today, amount);
        audit.record("PLAN_CHANGED sheet=" + id + " by=" + by + " name=" + personName + " start=" + plan.start()
                + " amount=" + amount.toPlainString());
        editDrafts(id, by, plan, amount, settings, claims, plans, periods, people, rollup, audit);
        response.send(plans.list(id));
    }

    /** Give each DRAFT claim the plan made the new amount, by the claim form's rules; one it refuses is skipped. */
    private static void editDrafts(String id, String by, PlanResponse plan, BigDecimal amount,
            SettingRepository settings, ClaimRepository claims, PlanRepository plans, PeriodRepository periods,
            PersonRepository people, Rollup rollup, Audit audit) {
        String target = plan.sheet() == null ? id : plan.sheet();
        for (long cid : plans.madeClaims(plan.id())) {
            ClaimResponse current = claims.find(target, cid);
            if (current == null || !"DRAFT".equals(current.status())) continue;
            try {
                if (!target.equals(id)) settings.refuseViewer(target, by);
                if (current.lockedBy() != null && !current.lockedBy().equals(by)) continue;
                BigDecimal linesTotal = claims.linesTotal(target, cid);
                if (linesTotal != null && amount.compareTo(linesTotal) != 0) continue;
                LocalDate date = LocalDate.parse(current.date());
                periods.requireOpen(target, ClaimRepository.dueByOf(current));
                people.requireNotRetiredOn(target, current.personId(), date);
                String personName = claims.personName(target, current.personId());
                if (personName == null) continue;
                Rollup.Snapshot figuresBefore = rollup.snapshot(target);
                if (!claims.updateDraft(target, cid, amount, date, current.note(), null)) continue;
                claims.setEditedBy(target, cid, by);
                audit.record("CLAIM_EDITED sheet=" + target + " by=" + by + " person=" + personName
                        + " amount=" + amount.toPlainString() + " date=" + date);
                rollup.report(target, by, figuresBefore);
            } catch (InvalidSheetException refused) {
                // the claim form would refuse this edit: the draft keeps its amount
            }
        }
    }

    private static BigDecimal amount(String raw) throws InvalidSheetException {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) throw new InvalidSheetException("Enter an amount.");
        if (!text.matches("\\d{1,12}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter an amount of 0.00 or more with at most two decimals.");
        return new BigDecimal(text).setScale(2);
    }
}
