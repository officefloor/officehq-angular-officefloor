package net.officefloor.hq.app.sheet;

import java.util.Set;

/** The setting keys of a grade's proof threshold: {@code proof-threshold-} then the grade (A, B or C). Dated like the floor. */
public final class GradeProofThreshold {
    public static final String PREFIX = "proof-threshold-";
    private static final Set<String> GRADES = Set.of("A", "B", "C");

    private GradeProofThreshold() {
    }

    /** The grade a grade-proof-threshold key names, or null when the key is no grade-proof-threshold key. */
    public static String gradeOf(String key) {
        if (key == null || !key.startsWith(PREFIX)) {
            return null;
        }
        String grade = key.substring(PREFIX.length());
        return GRADES.contains(grade) ? grade : null;
    }
}
