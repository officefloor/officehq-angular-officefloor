package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a period before anything is written (its clashes with other periods are checked on save). */
public class ValidatePeriod {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody PeriodRequest request, Out<PeriodFields> fields)
            throws InvalidSheetRequestException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a period name.");
        }
        if (name.length() > 200) {
            throw new InvalidSheetRequestException("Enter a period name of at most 200 characters.");
        }
        LocalDate from = date(request.from(), "from");
        LocalDate to = date(request.to(), "to");
        if (to.isBefore(from)) {
            throw new InvalidSheetRequestException("The to-date must be on or after the from-date.");
        }
        String rawCap = request.cap() == null ? "" : request.cap().trim();
        Integer cap = null;
        if (!rawCap.isEmpty()) {
            if (!rawCap.matches("[0-9]{1,6}") || Integer.parseInt(rawCap) < 1) {
                throw new InvalidSheetRequestException("Enter a cap as a whole number of at least 1, or leave it blank.");
            }
            cap = Integer.parseInt(rawCap);
        }
        fields.set(new PeriodFields(name, from, to, cap));
    }

    private static LocalDate date(String raw, String which) throws InvalidSheetRequestException {
        String t = raw == null ? "" : raw.trim();
        try {
            return LocalDate.parse(t, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter a " + which + "-date as yyyy-mm-dd.");
        }
    }
}
