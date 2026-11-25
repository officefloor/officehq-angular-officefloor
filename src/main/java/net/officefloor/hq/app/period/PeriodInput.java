package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** A validated period body: name, from and to dates (from on or before to) and user. */
public record PeriodInput(String name, LocalDate from, LocalDate to, String user, Integer cap) {

    public PeriodInput(String name, LocalDate from, LocalDate to, String user) {
        this(name, from, to, user, null);
    }


    public static PeriodInput of(PeriodRequest request) throws InvalidPeriodException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPeriodException("Sign in first.");
        if (name.isEmpty()) throw new InvalidPeriodException("Enter a name.");
        if (name.length() > 200) throw new InvalidPeriodException("Enter a name of at most 200 characters.");
        LocalDate from = date(request.from(), "from");
        LocalDate to = date(request.to(), "to");
        if (from.isAfter(to)) throw new InvalidPeriodException("The from-date must be on or before the to-date.");
        Integer cap = null;
        String c = request.cap() == null ? "" : request.cap().trim();
        if (!c.isEmpty()) {
            if (!c.matches("\\d{1,9}") || Integer.parseInt(c) < 1)
                throw new InvalidPeriodException("Enter a cap as a whole number of at least 1, or leave it blank.");
            cap = Integer.parseInt(c);
        }
        return new PeriodInput(name, from, to, user, cap);
    }

    private static LocalDate date(String text, String which) throws InvalidPeriodException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) throw new InvalidPeriodException("Enter a " + which + "-date.");
        try {
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException("Enter a " + which + "-date as yyyy-mm-dd.");
        }
    }
}
