package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.List;

/** One pause of a plan: from the day it was paused up to (not including) the day it was resumed (null: still paused). */
public record PlanPause(LocalDate pausedOn, LocalDate resumedOn) {

    /** Whether the plan date falls in the pause, so is skipped. */
    public boolean skips(LocalDate date) {
        return !date.isBefore(pausedOn) && (resumedOn == null || date.isBefore(resumedOn));
    }

    static boolean skipped(List<PlanPause> pauses, LocalDate date) {
        for (PlanPause p : pauses) {
            if (p.skips(date)) {
                return true;
            }
        }
        return false;
    }
}
