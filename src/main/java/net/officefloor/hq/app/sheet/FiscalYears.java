package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Fiscal years: a fiscal year starts on the first day of the sheet's fiscal year start month and is named FY<yyyy>
 * by the calendar year that first day falls in.
 */
final class FiscalYears {
    private FiscalYears() {
    }

    /** The name (FY<yyyy>) of the fiscal year {@code date} falls in. */
    static String name(LocalDate date, int startMonth) {
        int year = date.getMonthValue() >= startMonth ? date.getYear() : date.getYear() - 1;
        return "FY" + year;
    }

    /** The first month of the fiscal year named by {@code year}. */
    static YearMonth first(int year, int startMonth) {
        return YearMonth.of(year, startMonth);
    }
}
