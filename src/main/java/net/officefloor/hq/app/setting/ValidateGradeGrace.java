package net.officefloor.hq.app.setting;

import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads a grade's grace days; refuses a grade that is not one of the sheet's grades, and grace days that are not a whole number of
 * days, 0 or more (blank: none).
 */
public class ValidateGradeGrace {
    private static final Pattern DAYS = Pattern.compile("\\d{1,5}");

    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, net.officefloor.hq.app.grade.GradeRepository grades, @PathVariable("grade") String grade, @RequestBody SettingRequest request,
            Out<GradeGrace> body, Out<SettingFrom> from) throws InvalidSettingException {
        from.set(SettingFrom.of(request));
        String g = grade == null ? "" : grade.trim();
        if (!grades.isGrade(sheetId, g)) {
            throw new InvalidSettingException("The grade must be one of the sheet's grades.");
        }
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new GradeGrace(g, null));
            return;
        }
        if (!DAYS.matcher(value).matches()) {
            throw new InvalidSettingException("The grace days must be a whole number of days, 0 or more, or blank.");
        }
        body.set(new GradeGrace(g, Integer.parseInt(value)));
    }
}
