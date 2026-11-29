package net.officefloor.hq.app.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * A person's plan: a draft claim of the amount on the start, then every N days (every), or monthly on a
 * day of the month (day; every is then null), up to the end; generated is how many claims it has made.
 */
public record Plan(long id, String sheetId, long personId, BigDecimal amount, LocalDate start, Integer every,
        Integer day, LocalDate end, int generated) {

    /** The plan dates from the start up to and including the last date, in date order. */
    public List<LocalDate> dates(LocalDate last) {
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
