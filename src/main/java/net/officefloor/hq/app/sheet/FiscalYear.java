package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** Fiscal years: a fiscal year starts on the first of the sheet's fiscal start month and is named FY<yyyy> by the
 *  calendar year its first day falls in. */
public final class FiscalYear {
    private FiscalYear() {
    }

    /** The name (FY<yyyy>) of the fiscal year the date falls in. */
    public static String nameOf(LocalDate date, int startMonth) {
        int year = date.getMonthValue() >= startMonth ? date.getYear() : date.getYear() - 1;
        return "FY" + year;
    }

    /** The first day of the fiscal year named by the year. */
    public static LocalDate firstDay(int year, int startMonth) {
        return LocalDate.of(year, startMonth, 1);
    }

    /** The last day of the fiscal year named by the year. */
    public static LocalDate lastDay(int year, int startMonth) {
        return firstDay(year, startMonth).plusYears(1).minusDays(1);
    }
}
