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

    /** The cap on open claims per person: null when blank, else a whole number of 1 or more. */
    static Integer cap(PeriodRequest request) throws InvalidSheetException {
        String text = request == null || request.cap() == null ? "" : request.cap().strip();
        if (text.isEmpty()) {
            return null;
        }
        if (!text.matches("[0-9]{1,9}")) {
            throw new InvalidSheetException("The cap must be a whole number.");
        }
        int cap = Integer.parseInt(text);
        if (cap < 1) {
            throw new InvalidSheetException("The cap must be at least 1.");
        }
        return cap;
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
