package net.officefloor.hq.app.setting;

import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads a grade's own proof threshold; refuses a grade that is not A, B or C, and a value that is not money of
 * 0.00 or more with up to two decimals (blank: none of its own, so the sheet's applies).
 */
public class ValidateGradeProofThreshold {
    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final Pattern MONEY = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public void validate(@PathVariable("grade") String grade, @RequestBody SettingRequest request,
            Out<GradeProofThreshold> body, Out<SettingFrom> from) throws InvalidSettingException {
        from.set(SettingFrom.of(request));
        String g = grade == null ? "" : grade.trim();
        if (!GRADES.contains(g)) {
            throw new InvalidSettingException("The grade must be A, B or C.");
        }
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new GradeProofThreshold(g, null));
            return;
        }
        if (!MONEY.matcher(value).matches()) {
            throw new InvalidSettingException(
                    "The proof threshold must be an amount of 0.00 or more, with up to two decimals, or blank.");
        }
        String[] parts = value.split("\\.");
        String frac = parts.length > 1 ? (parts[1] + "00").substring(0, 2) : "00";
        body.set(new GradeProofThreshold(g, Long.parseLong(parts[0]) * 100 + Long.parseLong(frac)));
    }
}
