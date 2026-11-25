package net.officefloor.hq.app.sheet;

import java.util.Set;

/** The setting keys of a grade's own terms: {@code terms-} then the grade (A, B or C). */
public final class GradeTerms {
    public static final String PREFIX = "terms-";
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    private GradeTerms() {
    }

    /** The grade a grade-terms key names, or null when the key is no grade-terms key. */
    public static String gradeOf(String key) {
        if (key == null || !key.startsWith(PREFIX)) {
            return null;
        }
        String grade = key.substring(PREFIX.length());
        return GRADES.contains(grade) ? grade : null;
    }
}
