package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.List;

/** A stored period of a sheet: its name and its from and to dates, inclusive. */
record Period(String name, LocalDate from, LocalDate to) {

    boolean contains(LocalDate date) {
        return !date.isBefore(from) && !date.isAfter(to);
    }

    /** The name of the period among {@code periods} containing {@code date}; null when none does. */
    static String of(List<Period> periods, LocalDate date) {
        for (Period p : periods) {
            if (p.contains(date)) {
                return p.name();
            }
        }
        return null;
    }
}
