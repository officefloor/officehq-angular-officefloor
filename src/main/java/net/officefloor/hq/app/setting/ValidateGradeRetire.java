package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the grade to retire and refuse an unknown one before anything is loaded or written. */
public class ValidateGradeRetire {

    public void validate(@RequestBody GradeRetireRequest request, Out<RetiredGrade> body) throws InvalidSettingException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!net.officefloor.hq.app.sheet.Sheet.isGradeCode(grade)) {
            throw new InvalidSettingException("The grade must be one of the sheet's grades.");
        }
        body.set(new RetiredGrade(grade));
    }
}
