package net.officefloor.hq.app.claim;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/** Business-day counting for a claim's due-by: Saturdays, Sundays and the given holidays are skipped. */
public final class BusinessDays {

    private BusinessDays() {
    }

    /** True when the day is not a Saturday, Sunday or one of the holidays. */
    public static boolean isBusinessDay(LocalDate day, Set<LocalDate> holidays) {
        DayOfWeek d = day.getDayOfWeek();
        return d != DayOfWeek.SATURDAY && d != DayOfWeek.SUNDAY && !holidays.contains(day);
    }

    /** The {@code terms}-th business day after {@code date}, counting from the day after it; the date
     *  itself when terms is 0 or less. */
    public static LocalDate after(LocalDate date, int terms, Set<LocalDate> holidays) {
        LocalDate day = date;
        for (int n = 0; n < terms; ) {
            day = day.plusDays(1);
            if (isBusinessDay(day, holidays)) n++;
        }
        return day;
    }
}
