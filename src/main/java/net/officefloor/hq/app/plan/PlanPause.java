package net.officefloor.hq.app.plan;

import java.time.LocalDate;

/** A pause of a plan: from {@code pausedOn} (inclusive) to {@code resumedOn} (exclusive), or open while it is null. */
public record PlanPause(LocalDate pausedOn, LocalDate resumedOn) {
    /** Whether the plan date falls in the pause, and so is skipped. */
    public boolean skips(LocalDate date) {
        return !date.isBefore(pausedOn) && (resumedOn == null || date.isBefore(resumedOn));
    }
}
