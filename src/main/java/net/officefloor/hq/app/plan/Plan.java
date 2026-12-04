package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * A person's plan: its amount (two decimals) every `every` days, or monthly on day `day` of the month (the
 * other null), from its start to its end date (yyyy-mm-dd), how many claims it has made so far, and its next
 * dates: the first five plan dates after the sheet's today and on or before its end.
 */
public record Plan(long id, long personId, String amount, String start, Integer every, Integer day, String end,
        int generated, List<String> nextDates) {

    /** How many next dates a plan shows. */
    public static final int NEXT_DATES = 5;

    /** The first {@link #NEXT_DATES} plan dates after the given today and on or before the plan's end. */
    public static List<String> nextDates(String start, Integer every, Integer day, String end, LocalDate today) {
        Plan shape = new Plan(0, 0, "0.00", start, every, day, end, 0, List.of());
        List<String> next = new ArrayList<>();
        for (LocalDate d : shape.datesUpTo(LocalDate.parse(end))) {
            if (d.isAfter(today)) {
                next.add(d.toString());
                if (next.size() == NEXT_DATES) {
                    break;
                }
            }
        }
        return next;
    }

    /**
     * The plan dates from the start up to and including the given last date: every N days from the start, or
     * the plan's day in each month from the start's month (a day beyond the month's length on its last day),
     * dates before the start left out.
     */
    public List<LocalDate> datesUpTo(LocalDate last) {
        List<LocalDate> dates = new ArrayList<>();
        LocalDate from = LocalDate.parse(start);
        if (day != null) {
            for (YearMonth m = YearMonth.from(from); !m.atDay(1).isAfter(last); m = m.plusMonths(1)) {
                LocalDate d = m.atDay(Math.min(day, m.lengthOfMonth()));
                if (!d.isBefore(from) && !d.isAfter(last)) {
                    dates.add(d);
                }
            }
        } else {
            for (LocalDate d = from; !d.isAfter(last); d = d.plusDays(every)) {
                dates.add(d);
            }
        }
        return dates;
    }
}
