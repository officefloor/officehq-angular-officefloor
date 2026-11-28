package net.officefloor.hq.app.person;

import java.util.List;

/** A grade a person has from a date (yyyy-mm-dd; null: from the beginning of time). */
public record GradeFrom(String from, String grade) {

    /** The grade in force on a date (yyyy-mm-dd): the latest from-date on or before it, or null. */
    public static String at(List<GradeFrom> grades, String date) {
        GradeFrom best = null;
        for (GradeFrom g : grades) {
            if (g.from() != null && (date == null || g.from().compareTo(date) > 0)) continue;
            if (best == null || (best.from() == null ? "" : best.from()).compareTo(g.from() == null ? "" : g.from()) < 0)
                best = g;
        }
        return best == null ? null : best.grade();
    }
}
