package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates setting a claim's due-by: the new due-by is a real date yyyy-MM-dd. */
public class ValidateDueBy {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody DueByRequest request, Out<ValidDueBy> dueBy) throws InvalidClaimStatusException {
        String text = request == null || request.dueBy() == null ? "" : request.dueBy().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimStatusException("Enter the claim's new due-by", false);
        }
        LocalDate date;
        try {
            date = LocalDate.parse(text, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimStatusException("Enter the claim's new due-by as yyyy-mm-dd", false);
        }
        dueBy.set(new ValidDueBy(date));
    }
}
