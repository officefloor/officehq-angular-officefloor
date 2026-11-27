package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;

/** Pausing and resuming a plan, shared by {@link PausePlan} and {@link ResumePlan}. */
final class PlanPauses {
    private PlanPauses() {
    }

    static SheetResponse apply(String id, long planId, boolean pause, String event, String user, SheetStore store,
            Audit audit) throws InvalidSheetException {
        synchronized (store) {
            SheetStore.Plan plan = store.plans(id).stream().filter(p -> p.id() == planId).findFirst()
                    .orElseThrow(() -> new InvalidSheetException("No such plan on this sheet."));
            if (pause && plan.pausedOn() != null) {
                throw new InvalidSheetException("The plan is already paused.");
            }
            if (!pause && plan.pausedOn() == null) {
                throw new InvalidSheetException("The plan is not paused.");
            }
            LocalDate today = store.today(id);
            if (pause) {
                store.pausePlan(id, planId, today);
            } else {
                store.resumePlan(id, planId, plan.pausedOn(), today);
            }
            audit.record(AuditLines.line(event, id, user, "name=" + store.personName(id, plan.personId()),
                    "start=" + plan.start()));
            return SheetResponse.of(id, store);
        }
    }
}
