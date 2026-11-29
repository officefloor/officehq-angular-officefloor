package net.officefloor.hq.app.claim;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/** Counting terms in business days: every day but Saturday, Sunday and the sheet's holidays. */
public final class BusinessDays {

    private BusinessDays() {
    }

    /** Whether the day is a business day, given the sheet's holidays. */
    public static boolean isBusinessDay(LocalDate day, Set<LocalDate> holidays) {
        DayOfWeek dow = day.getDayOfWeek();
        return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY && !holidays.contains(day);
    }

    /** The terms-th business day after the date, counting from the day after it; the date itself for 0. */
    public static LocalDate after(LocalDate date, int terms, Set<LocalDate> holidays) {
        LocalDate day = date;
        int left = terms;
        while (left > 0) {
            day = day.plusDays(1);
            if (isBusinessDay(day, holidays)) left--;
        }
        return day;
    }
}
