package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the default grade; refuses anything but one of the grades (A, B or C) or blank (A). */
public class ValidateDefaultGrade {
    private static final List<String> GRADES = List.of("A", "B", "C");

    public void validate(@RequestBody SettingRequest request, Out<DefaultGrade> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (!value.isEmpty() && !GRADES.contains(value)) {
            throw new InvalidSettingException("The default grade must be A, B or C, or blank.");
        }
        body.set(new DefaultGrade(value));
    }
}
