package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the new due-by for a claim and check it is a real date before anything is loaded. */
public class ValidateDueBy {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody DueByRequest request, Out<DueBySetting> settingOut) throws InvalidClaimException {
        String text = request == null || request.dueBy() == null ? "" : request.dueBy().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("Give the claim's new due-by.");
        }
        try {
            settingOut.set(new DueBySetting(LocalDate.parse(text, ISO)));
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The due-by must be a real date (yyyy-mm-dd).");
        }
    }
}
