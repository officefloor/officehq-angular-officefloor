package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.Collection;

/** One of a person's grades, in force from its from-date (null: from the beginning of time) until the next one. */
public record GradeFrom(String grade, LocalDate from) implements java.io.Serializable {

    /** The grade in force on a date: the one with the latest from-date on or before it; null when none applies. */
    public static String inForce(Collection<GradeFrom> grades, LocalDate date) {
        GradeFrom best = null;
        for (GradeFrom g : grades) {
            if (g.from() != null && g.from().isAfter(date)) continue;
            if (best == null || startsAfter(g, best)) best = g;
        }
        return best == null ? null : best.grade();
    }

    private static boolean startsAfter(GradeFrom a, GradeFrom b) {
        if (a.from() == null) return false;
        return b.from() == null || a.from().isAfter(b.from());
    }
}
