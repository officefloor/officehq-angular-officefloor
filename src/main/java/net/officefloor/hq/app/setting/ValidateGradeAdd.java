package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the grade to add and refuse a code that is not one to three capital letters before anything is
 *  loaded or written. */
public class ValidateGradeAdd {

    public void validate(@RequestBody GradeAddRequest request, Out<AddedGrade> body) throws InvalidSettingException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!Sheet.isGradeCode(grade)) {
            throw new InvalidSettingException("A grade must be one to three capital letters.");
        }
        body.set(new AddedGrade(grade));
    }
}
