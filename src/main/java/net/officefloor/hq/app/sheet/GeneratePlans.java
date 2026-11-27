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
 * refuses is skipped (and tried again next time). Each claim made is audited as CLAIM_ADDED. Responds with the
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
                LocalDate last = plan.end().isBefore(today) ? plan.end() : today;
                for (LocalDate d : plan.dates(last)) {
                    if (plan.made().contains(d) || plan.skipped(d)) {
                        continue;
                    }
                    try {
                        store.checkOpenPeriod(id, store.dueByFor(id, plan.personId(), d));
                        store.checkNotRetired(id, plan.personId(), d);
                    } catch (InvalidSheetException refused) {
                        continue;
                    }
                    Rollup before = Rollup.of(id, store);
                    if (!store.addClaim(id, plan.personId(), plan.amount(), d, "", null, by)) {
                        continue;
                    }
                    store.markPlanMade(id, plan.id(), d);
                    made++;
                    String person = store.personName(id, plan.personId());
                    audit.record(AuditLines.line("CLAIM_ADDED", id, user, "person=" + person,
                            "amount=" + plan.amount().toPlainString(), "date=" + d));
                    Claims.lateEntry(id, user, store, audit, plan.personId(), person, plan.amount(), d);
                    Rollup.record(before, id, user, store, audit);
                }
            }
            response.send(new GeneratePlansResponse(SheetResponse.of(id, store), made));
        }
    }
}
