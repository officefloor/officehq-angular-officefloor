package net.officefloor.hq.app.setting;

import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads a grade's grace days; refuses a grade that is not A, B or C, and grace days that are not a whole number of
 * days, 0 or more (blank: none).
 */
public class ValidateGradeGrace {
    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final Pattern DAYS = Pattern.compile("\\d{1,5}");

    public void validate(@PathVariable("grade") String grade, @RequestBody SettingRequest request,
            Out<GradeGrace> body, Out<SettingFrom> from) throws InvalidSettingException {
        from.set(SettingFrom.of(request));
        String g = grade == null ? "" : grade.trim();
        if (!GRADES.contains(g)) {
            throw new InvalidSettingException("The grade must be A, B or C.");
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
