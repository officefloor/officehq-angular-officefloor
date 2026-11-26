package net.officefloor.hq.app.sheet;

import java.util.Set;

/** The setting keys of a grade's clerk limit: {@code clerk-limit-} then the grade (A, B or C). Dated like the floor. */
public final class GradeClerkLimit {
    public static final String PREFIX = "clerk-limit-";
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    private GradeClerkLimit() {
    }

    /** The grade a grade-clerk-limit key names, or null when the key is no grade-clerk-limit key. */
    public static String gradeOf(String key) {
        if (key == null || !key.startsWith(PREFIX)) {
            return null;
        }
        String grade = key.substring(PREFIX.length());
        return GRADES.contains(grade) ? grade : null;
    }
}
