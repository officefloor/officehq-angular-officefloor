package net.officefloor.hq.app.sheet;

import java.util.Set;

/** The setting keys of a grade's grace days: {@code grace-} then the grade (A, B or C). Dated like the floor. */
public final class GradeGrace {
    public static final String PREFIX = "grace-";
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    private GradeGrace() {
    }

    /** The grade a grade-grace key names, or null when the key is no grade-grace key. */
    public static String gradeOf(String key) {
        if (key == null || !key.startsWith(PREFIX)) {
            return null;
        }
        String grade = key.substring(PREFIX.length());
        return GRADES.contains(grade) ? grade : null;
    }
}
