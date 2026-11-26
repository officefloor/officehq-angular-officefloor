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
 * as with the bulk actions; an archived sheet is refused. A plan naming a descendant sheet makes its claims there instead,
 * for the person of the same name (none when there is none, or that sheet is archived), by that sheet's rules and
 * audited in that sheet's audit; this sheet's today still bounds its dates and it still counts what it made.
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
        LocalDate today = repository.today(id);
        record Made(String name, java.math.BigDecimal amount, LocalDate date, boolean late) {
        }
        // The claims made on each sheet (this sheet first, then the descendants plans name, as first met), with the
        // sheet as it was before.
        java.util.Map<String, List<Made>> made = new java.util.LinkedHashMap<>();
        java.util.Map<String, Sheet> before = new java.util.HashMap<>();
        made.put(id, new ArrayList<>());
        before.put(id, repository.find(id));
        int count = 0;
        for (SheetRepository.StoredPlan plan : repository.storedPlans(id)) {
            String target = plan.targetSheet() == null ? id : plan.targetSheet();
            long personId = plan.personId();
            if (!target.equals(id)) {
                Long other = repository.personIdByOwnName(target, repository.personName(id, plan.personId()));
                if (other == null || repository.isArchived(target)) {
                    continue; // no such person there: the plan makes nothing
                }
                personId = other;
                if (!made.containsKey(target)) {
                    repository.lockSheet(target);
                    made.put(target, new ArrayList<>());
                    before.put(target, repository.find(target));
                }
            }
            java.util.Set<LocalDate> done = repository.planDatesMade(id, plan.id());
            LocalDate last = plan.end().isBefore(today) ? plan.end() : today;
            java.util.function.Predicate<LocalDate> skipped = repository.planSkipped(id, plan.id());
            for (LocalDate d : plan.datesUpTo(last)) {
                if (done.contains(d) || skipped.test(d)) {
                    continue;
                }
                try {
                    repository.checkOpenPeriod(target, repository.dueByFor(target, personId, d));
                    repository.checkNotRetired(target, personId, d);
                } catch (ClosedPeriodException | InvalidClaimException e) {
                    continue;
                }
                long cid = repository.addClaim(target, personId, plan.amount(), d, "", null, (String) null);
                repository.logClaimStatus(target, cid, user);
                repository.planMade(id, plan.id(), d, cid);
                made.get(target).add(new Made(repository.personName(target, personId), plan.amount(), d,
                        repository.lateEntry(target, cid)));
                count++;
            }
        }
        Sheet after = null;
        for (java.util.Map.Entry<String, List<Made>> e : made.entrySet()) {
            String sid = e.getKey();
            Sheet now = repository.find(sid);
            if (sid.equals(id)) {
                after = now;
            }
            for (Made m : e.getValue()) {
                audit.claimAdded(sid, user, m.name(), m.amount(), m.date());
                if (m.late()) {
                    audit.lateEntry(sid, user, m.name(), m.amount(), m.date());
                }
            }
            audit.rollup(sid, user, before.get(sid), now);
        }
        result.set(new GeneratePlansResult(after, count));
    }
}
