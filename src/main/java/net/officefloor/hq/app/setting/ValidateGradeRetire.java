package net.officefloor.hq.app.setting;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the grade to retire and refuse an unknown one before anything is loaded or written. */
public class ValidateGradeRetire {

    private static final Set<String> GRADES = Set.of("A", "B", "C");

    public void validate(@RequestBody GradeRetireRequest request, Out<RetiredGrade> body) throws InvalidSettingException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(grade)) {
            throw new InvalidSettingException("The grade must be A, B or C.");
        }
        body.set(new RetiredGrade(grade));
    }
}
