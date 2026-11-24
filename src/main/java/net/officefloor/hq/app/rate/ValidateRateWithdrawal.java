package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the rate to withdraw and check it before anything is loaded or written. */
public class ValidateRateWithdrawal {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody RateWithdrawRequest request, Out<RateWithdrawal> body)
            throws InvalidRateException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!Sheet.isGradeCode(grade)) {
            throw new InvalidRateException(RateRules.UNKNOWN_GRADE);
        }
        String fromText = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!fromText.isEmpty() && !"start".equals(fromText)) {
            try {
                from = LocalDate.parse(fromText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The from-date must be a real date (yyyy-mm-dd).");
            }
        }
        body.set(new RateWithdrawal(grade, from));
    }
}
