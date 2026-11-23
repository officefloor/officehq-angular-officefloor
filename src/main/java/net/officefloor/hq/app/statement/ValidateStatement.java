package net.officefloor.hq.app.statement;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the statement's as-of date and check it is a real date before anything is loaded or written. */
public class ValidateStatement {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody(required = false) StatementRequest request, Out<StatementAsOf> asOf)
            throws StatementRefusedException {
        String text = request == null || request.asOf() == null ? "" : request.asOf().trim();
        if (text.isEmpty()) {
            asOf.set(new StatementAsOf(null));
            return;
        }
        try {
            asOf.set(new StatementAsOf(LocalDate.parse(text, ISO)));
        } catch (DateTimeParseException e) {
            throw new StatementRefusedException("The as-of date must be a real date (yyyy-mm-dd).");
        }
    }
}
