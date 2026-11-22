package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** A person's plan: a claim of {@code amount} on every plan date up to the end — either the start, then every
 *  {@code every} days, or (when {@code day} is set) monthly on that day of the month from the start's month, a day beyond
 *  the month's length falling on its last day, dates before the start left out. {@code generated} is how many claims it
 *  has made so far. */
public record Plan(long id, String sheetId, long personId, BigDecimal amount, LocalDate start, Integer every, Integer day,
        LocalDate end, int generated) {

    /** The plan dates from the start up to {@code last} (inclusive), in date order. */
    public List<LocalDate> datesUpTo(LocalDate last) {
        List<LocalDate> dates = new ArrayList<>();
        if (day != null) {
            for (LocalDate month = start.withDayOfMonth(1); !month.isAfter(last); month = month.plusMonths(1)) {
                LocalDate date = month.withDayOfMonth(Math.min(day, month.lengthOfMonth()));
                if (!date.isBefore(start) && !date.isAfter(last)) {
                    dates.add(date);
                }
            }
        } else {
            for (LocalDate date = start; !date.isAfter(last); date = date.plusDays(every)) {
                dates.add(date);
            }
        }
        return dates;
    }

    /** The first {@code count} plan dates after {@code today} and on or before the end, in date order. */
    public List<LocalDate> nextDates(LocalDate today, int count) {
        List<LocalDate> next = new ArrayList<>();
        if (today == null) {
            return next;
        }
        if (day != null) {
            LocalDate month = (today.isBefore(start) ? start : today).withDayOfMonth(1);
            for (; next.size() < count && !month.isAfter(end); month = month.plusMonths(1)) {
                LocalDate date = month.withDayOfMonth(Math.min(day, month.lengthOfMonth()));
                if (date.isAfter(today) && !date.isBefore(start) && !date.isAfter(end)) {
                    next.add(date);
                }
            }
        } else {
            LocalDate date = start;
            if (!start.isAfter(today)) {
                long steps = java.time.temporal.ChronoUnit.DAYS.between(start, today) / every + 1;
                date = start.plusDays(steps * every);
            }
            for (; next.size() < count && !date.isAfter(end); date = date.plusDays(every)) {
                next.add(date);
            }
        }
        return next;
    }
}
