package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Generate the plans' claims: for every plan on the sheet, in the order they were added, a DRAFT claim with the
 * plan's amount and an empty note for every plan date (the start, then every N days; or the plan's day of every month) up to the plan's end and the
 * sheet's today that has none yet, dated that day. A date skipped by a pause (on or after the day the plan was paused and before the day it was resumed)
 * makes nothing. Each is checked by the claim form's rules; a date the form
 * refuses is skipped (and tried again next time). Each claim made is audited as CLAIM_ADDED. A plan naming a descendant sheet makes its claims for the person of the same name on that sheet (none
 * when there is none, or that sheet is archived), by that sheet's rules, audited in that sheet's audit. Responds with the
 * sheet and how many were made.
 */
public class GeneratePlans {
    public void generate(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            ObjectResponse<GeneratePlansResponse> response) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        if (Viewers.is(id, user, store)) {
            // a viewer's generate goes through as a bulk action does: nothing made, nothing written
            response.send(new GeneratePlansResponse(SheetResponse.of(id, store), 0));
            return;
        }
        Archives.refuse(id, store);
        store.ensure(id);
        String by = user == null ? null : user.trim();
        int made = 0;
        synchronized (store) {
            LocalDate today = store.today(id);
            for (SheetStore.Plan plan : store.plans(id)) {
                // the sheet the claims go to, and the person on it they are for
                String to = id;
                long personId = plan.personId();
                if (plan.targetSheet() != null) {
                    to = plan.targetSheet();
                    if (!store.exists(to) || Archives.is(to, store)) {
                        continue;
                    }
                    Long there = store.personIdByExactName(to, store.personName(id, plan.personId()));
                    if (there == null) {
                        continue;
                    }
                    personId = there;
                }
                LocalDate last = plan.end().isBefore(today) ? plan.end() : today;
                for (LocalDate d : plan.dates(last)) {
                    if (plan.made().contains(d) || plan.skipped(d)) {
                        continue;
                    }
                    try {
                        store.checkOpenPeriod(to, store.dueByFor(to, personId, d));
                        store.checkNotRetired(to, personId, d);
                    } catch (InvalidSheetException refused) {
                        continue;
                    }
                    Rollup before = Rollup.of(to, store);
                    if (!store.addClaim(to, personId, plan.amount(), d, "", null, by)) {
                        continue;
                    }
                    store.markPlanMade(id, plan.id(), d);
                    store.markClaimPlan(to, store.newestClaimId(to), plan.id());
                    made++;
                    String person = store.personName(to, personId);
                    audit.record(AuditLines.line("CLAIM_ADDED", to, user, "person=" + person,
                            "amount=" + plan.amount().toPlainString(), "date=" + d));
                    Claims.lateEntry(to, user, store, audit, personId, person, plan.amount(), d);
                    Rollup.record(before, to, user, store, audit);
                }
            }
            response.send(new GeneratePlansResponse(SheetResponse.of(id, store), made));
        }
    }
}
