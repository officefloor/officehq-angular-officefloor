package net.officefloor.hq.app.plan;

import java.util.List;

/**
 * A plan as the screen shows it: whose it is, its amount, start, interval (days) or day of the month (the other null),
 * end, how many claims it has made, and its next dates (the first five plan dates after the sheet's today and on or
 * before the end, leaving out the dates a pause skips), whether it is paused now, and its amount changes, oldest first; and the descendant sheet its claims are made on (null: its own).
 */
public record PlanResponse(long id, long personId, String amount, String start, Integer every, Integer day, String end,
        int generated, List<String> nextDates, boolean paused, List<PlanChange> changes, String sheet) {

    PlanResponse withPaused(boolean now) {
        return new PlanResponse(id, personId, amount, start, every, day, end, generated, nextDates, now, changes, sheet);
    }

    PlanResponse withChanges(List<PlanChange> list) {
        return new PlanResponse(id, personId, amount, start, every, day, end, generated, nextDates, paused,
                List.copyOf(list), sheet);
    }

    PlanResponse withNextDates(List<String> next) {
        return new PlanResponse(id, personId, amount, start, every, day, end, generated, List.copyOf(next), paused, changes, sheet);
    }
}
