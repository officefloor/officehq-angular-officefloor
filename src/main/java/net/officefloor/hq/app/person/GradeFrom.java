package net.officefloor.hq.app.person;

import java.util.List;

/** A grade a person holds from a date (yyyy-mm-dd); a null from-date applies from the start. */
public record GradeFrom(String grade, String from) {

    /**
     * The grade in force on a date (yyyy-mm-dd): the one with the latest from-date on or before it;
     * null when none applies.
     */
    public static String on(List<GradeFrom> grades, String date) {
        GradeFrom best = null;
        for (GradeFrom g : grades) {
            if (g.from() != null && g.from().compareTo(date) > 0) {
                continue;
            }
            if (best == null || (best.from() == null ? "" : best.from())
                    .compareTo(g.from() == null ? "" : g.from()) <= 0) {
                best = g;
            }
        }
        return best == null ? null : best.grade();
    }
}
