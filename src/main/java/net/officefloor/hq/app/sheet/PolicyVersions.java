package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The sheet's policy versions: the policy settings (rounding, floor, cap, terms, late-pct, clerk-limit) are versioned
 * together, every change to one of them a new version numbered from 1 in the order made. The version in force on a
 * date is the number of versions whose from-date is on or before it (a version with no from-date counts always).
 */
public final class PolicyVersions {
    public static final Set<String> KEYS = Set.of(ValidateSetting.ROUNDING, ValidateSetting.FLOOR, ValidateSetting.CAP,
            ValidateSetting.TERMS, ValidateSetting.LATE_PCT, ValidateSetting.CLERK_LIMIT);

    /** The from-dates of the versions, in the order made (null: no from-date). */
    private final List<LocalDate> froms = new ArrayList<>();

    void add(LocalDate from) {
        froms.add(from);
    }

    /** The current version number: how many versions have been made (0 with none). */
    public int current() {
        return froms.size();
    }

    /** The version in force on a date. */
    public int on(LocalDate date) {
        int n = 0;
        for (LocalDate from : froms) {
            if (from == null || !from.isAfter(date)) {
                n++;
            }
        }
        return n;
    }
}
