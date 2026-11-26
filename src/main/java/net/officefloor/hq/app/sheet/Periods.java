package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** Checks a period's fields. */
final class Periods {
    private Periods() {
    }

    static String name(PeriodRequest request) throws InvalidSheetException {
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty()) {
            throw new InvalidSheetException("A period name is required.");
        }
        if (name.length() > 200) {
            throw new InvalidSheetException("The period name must be at most 200 characters.");
        }
        return name;
    }

    static LocalDate date(String value, String what) throws InvalidSheetException {
        String text = value == null ? "" : value.strip();
        if (text.isEmpty()) {
            throw new InvalidSheetException("The " + what + "-date is required.");
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The " + what + "-date must be a date (yyyy-mm-dd).");
        }
    }
}
