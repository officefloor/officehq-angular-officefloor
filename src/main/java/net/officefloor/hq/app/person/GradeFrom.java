package net.officefloor.hq.app.person;

import java.util.List;

/**
 * A grade a person holds from a date (yyyy-mm-dd); a null from-date applies from the beginning of
 * time (the first grade a person was given).
 */
public record GradeFrom(String grade, String from) {

    /**
     * The grade in force on a date (yyyy-mm-dd) in a person's grades, listed with the one from the
     * start first and then by from-date: the one whose from-date is the latest on or before it.
     */
    public static String on(List<GradeFrom> grades, String date) {
        String found = null;
        for (GradeFrom g : grades) {
            if (g.from() == null || (date != null && g.from().compareTo(date) <= 0)) {
                found = g.grade();
            }
        }
        return found;
    }
}
