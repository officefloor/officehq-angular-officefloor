package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * A person's plan: a draft claim of the amount on the start, then every N days (every), or monthly on a
 * day of the month (day; every is then null), up to the end; generated is how many claims it has made.
 * Pauses are its pauses in the order made: a plan date on or after a pause's from and before its to
 * (none while still paused) is skipped. Changes are its amount changes in the order made; amount is the
 * amount now (that of the last change). Target is the descendant sheet its claims are made on, for the
 * person of the same name there (null for the plan's own sheet and person).
 */
public record Plan(long id, String sheetId, long personId, BigDecimal amount, LocalDate start, Integer every,
        Integer day, LocalDate end, int generated, List<Pause> pauses, List<Change> changes, String target) {

    /** A change of the plan's amount, made on the sheet's today (on). */
    public record Change(LocalDate on, BigDecimal amount) {
    }

    /**
     * The plan with its amount changes attached, in the order made: its amount becomes that of the last
     * change (the amount it was added with when there is none).
     */
    public Plan withChanges(List<Change> list) {
        BigDecimal now = list.isEmpty() ? amount : list.get(list.size() - 1).amount();
        return new Plan(id, sheetId, personId, now, start, every, day, end, generated, pauses, List.copyOf(list), target);
    }

    /** A pause: from the day it was paused to the day it was resumed (null while still paused). */
    public record Pause(LocalDate from, LocalDate to) {
        boolean skips(LocalDate date) {
            return !date.isBefore(from) && (to == null || date.isBefore(to));
        }
    }

    public Plan withPauses(List<Pause> list) {
        return new Plan(id, sheetId, personId, amount, start, every, day, end, generated, List.copyOf(list), changes, target);
    }

    /** Whether the plan is paused now (its last pause has not been resumed). */
    public boolean paused() {
        return !pauses.isEmpty() && pauses.get(pauses.size() - 1).to() == null;
    }

    /** Whether the plan date falls in a pause, and so is skipped. */
    public boolean skipped(LocalDate date) {
        return pauses.stream().anyMatch(p -> p.skips(date));
    }

    /** The plan dates from the start up to and including the last date, in date order, the skipped ones left out. */
    public List<LocalDate> dates(LocalDate last) {
        return allDates(last).stream().filter(d -> !skipped(d)).toList();
    }

    private List<LocalDate> allDates(LocalDate last) {
        List<LocalDate> dates = new ArrayList<>();
        if (day != null) {
            for (YearMonth m = YearMonth.from(start); !m.atDay(1).isAfter(last); m = m.plusMonths(1)) {
                LocalDate d = m.atDay(Math.min(day, m.lengthOfMonth()));
                if (!d.isBefore(start) && !d.isAfter(last)) dates.add(d);
            }
        } else {
            for (LocalDate d = start; !d.isAfter(last); d = d.plusDays(every)) dates.add(d);
        }
        return dates;
    }

    /** The first five plan dates after the day and on or before the end, in date order. */
    public List<LocalDate> nextDates(LocalDate after) {
        return dates(end).stream().filter(d -> d.isAfter(after)).limit(5).toList();
    }
}
