package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the default grade; refuses anything but one of the sheet's grades or blank (A). */
public class ValidateDefaultGrade {

    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, net.officefloor.hq.app.grade.GradeRepository grades, @RequestBody SettingRequest request, Out<DefaultGrade> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (!value.isEmpty() && !grades.isGrade(sheetId, value)) {
            throw new InvalidSettingException("The default grade must be one of the sheet's grades, or blank.");
        }
        body.set(new DefaultGrade(value));
    }
}
