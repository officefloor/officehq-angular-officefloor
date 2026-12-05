package net.officefloor.hq.app.statement;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the statement's as-of date from the body; refuses one that is not a real yyyy-MM-dd date (blank = now). */
public class ValidateStatement {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody(required = false) StatementRequest request, Out<StatementAsOf> body)
            throws StatementRefusedException {
        String raw = request == null || request.asof() == null ? "" : request.asof().trim();
        LocalDate date = null;
        if (!raw.isEmpty()) {
            try {
                date = LocalDate.parse(raw, ISO);
            } catch (DateTimeParseException e) {
                throw new StatementRefusedException("The statement date must be a date (yyyy-mm-dd).");
            }
        }
        body.set(new StatementAsOf(date));
    }
}
