package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Makes, for every plan on the sheet in the order they were added, a DRAFT claim with the plan's amount for every plan
 * date (the start, then every N days; or the day of every month for a monthly plan) up to the end and the sheet's today that has none yet and no pause skips, dated that day with an
 * empty note, by the claim form's rules: a date the form refuses (a closed period, the person retired) is skipped and
 * tried again next time. Audits each claim made, then the rollup. A viewer makes nothing (0 made, nothing written),
 * as with the bulk actions; an archived sheet is refused.
 */
public class ApplyGeneratePlans {
    public void apply(@PathVariable("sheetId") String sheetId,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<GeneratePlansResult> result) throws InvalidSheetIdException, SheetArchivedException {
        String id = SheetIds.valid(sheetId);
        if (repository.isViewer(id, user)) {
            result.set(new GeneratePlansResult(repository.today(id) == null ? null : repository.find(id), 0));
            return; // a viewer changes nothing
        }
        if (repository.isArchived(id)) {
            throw new SheetArchivedException();
        }
        repository.ensure(id);
        repository.lockSheet(id);
        Sheet before = repository.find(id);
        LocalDate today = repository.today(id);
        record Made(String name, java.math.BigDecimal amount, LocalDate date, boolean late) {
        }
        List<Made> made = new ArrayList<>();
        for (SheetRepository.StoredPlan plan : repository.storedPlans(id)) {
            java.util.Set<LocalDate> done = repository.planDatesMade(id, plan.id());
            LocalDate last = plan.end().isBefore(today) ? plan.end() : today;
            java.util.function.Predicate<LocalDate> skipped = repository.planSkipped(id, plan.id());
            for (LocalDate d : plan.datesUpTo(last)) {
                if (done.contains(d) || skipped.test(d)) {
                    continue;
                }
                try {
                    repository.checkOpenPeriod(id, repository.dueByFor(id, plan.personId(), d));
                    repository.checkNotRetired(id, plan.personId(), d);
                } catch (ClosedPeriodException | InvalidClaimException e) {
                    continue;
                }
                long cid = repository.addClaim(id, plan.personId(), plan.amount(), d, "", null, (String) null);
                repository.logClaimStatus(id, cid, user);
                repository.planMade(id, plan.id(), d, cid);
                made.add(new Made(repository.personName(id, plan.personId()), plan.amount(), d,
                        repository.lateEntry(id, cid)));
            }
        }
        Sheet after = repository.find(id);
        for (Made m : made) {
            audit.claimAdded(id, user, m.name(), m.amount(), m.date());
            if (m.late()) {
                audit.lateEntry(id, user, m.name(), m.amount(), m.date());
            }
        }
        audit.rollup(id, user, before, after);
        result.set(new GeneratePlansResult(after, made.size()));
    }
}
