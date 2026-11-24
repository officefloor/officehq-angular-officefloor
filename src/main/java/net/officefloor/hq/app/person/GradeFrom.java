package net.officefloor.hq.app.person;

import java.util.List;

/** One grade recorded for a person: the grade and the date it applies from (yyyy-mm-dd; null for
 *  the first grade the person was given, which applies from the beginning of time). */
public record GradeFrom(String grade, String from) implements java.io.Serializable {

    /** The grade in force on {@code date} (yyyy-mm-dd): the one with the latest from-date on or
     *  before it; null when none is. */
    public static String on(List<GradeFrom> grades, String date) {
        GradeFrom best = null;
        for (GradeFrom g : grades) {
            if (g.from() != null && (date == null || g.from().compareTo(date) > 0)) continue;
            if (best == null || (best.from() == null ? "" : best.from()).compareTo(g.from() == null ? "" : g.from()) < 0)
                best = g;
        }
        return best == null ? null : best.grade();
    }
}
