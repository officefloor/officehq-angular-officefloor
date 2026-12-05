package net.officefloor.hq.app.plan;

import java.time.LocalDate;

/**
 * A person's plan: an amount in cents, a start date, either every N days (at least 1, day 0) or monthly on a day of
 * the month (1 to 31, every 0), and an end date (not before the start), with how many claims it has made so far
 * its pauses (a date in a pause is skipped) and its amount changes, oldest first (the amount is the one now in force),
 * and the descendant sheet its claims are made on (null: its own sheet).
 */
public record Plan(long id, String sheetId, long personId, long amountCents, LocalDate start, int every,
        LocalDate end, int generated, int day, java.util.List<PlanPause> pauses,
        java.util.List<PlanChange> changes, String targetSheetId) {

    /** The sheet the plan's claims are made on: the descendant it names, else its own. */
    public String claimSheetId() {
        return targetSheetId == null ? sheetId : targetSheetId;
    }

    /** Whether the plan is paused now (paused and not yet resumed). */
    public boolean paused() {
        return pauses.stream().anyMatch(p -> p.resumedOn() == null);
    }

    /** Whether the plan date falls in one of the plan's pauses and so is skipped. */
    public boolean skipped(LocalDate d) {
        return pauses.stream().anyMatch(p -> p.skips(d));
    }

    /** Whether the plan runs monthly on a day of the month rather than every N days. */
    public boolean monthly() {
        return day > 0;
    }

    /** The plan's dates from its start up to and including the last date, in date order, skipped (paused) dates left out. */
    public java.util.List<LocalDate> dates(LocalDate last) {
        java.util.List<LocalDate> out = new java.util.ArrayList<>();
        if (monthly()) {
            for (java.time.YearMonth m = java.time.YearMonth.from(start); !m.atDay(1).isAfter(last); m = m.plusMonths(1)) {
                LocalDate d = m.atDay(Math.min(day, m.lengthOfMonth()));
                if (d.isBefore(start)) continue;
                if (d.isAfter(last)) break;
                out.add(d);
            }
        } else {
            for (LocalDate d = start; !d.isAfter(last); d = d.plusDays(every)) {
                out.add(d);
            }
        }
        out.removeIf(this::skipped);
        return out;
    }

    /** The first {@code count} plan dates after {@code today} and on or before the end, in date order; none while paused. */
    public java.util.List<LocalDate> nextDates(LocalDate today, int count) {
        if (paused()) return java.util.List.of();
        return dates(end).stream().filter(d -> d.isAfter(today)).limit(count).toList();
    }
}
