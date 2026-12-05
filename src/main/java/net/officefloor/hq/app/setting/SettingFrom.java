package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.sheet.Sheet;

/** The from-date a dated setting is saved from, once read and checked; null date: none given (the sheet's today). */
public record SettingFrom(LocalDate date) {

    /** Reads the from-date of a request (blank: none); refuses one that is not a date (yyyy-mm-dd). */
    public static SettingFrom of(SettingRequest request) throws InvalidSettingException {
        String from = request == null || request.from() == null ? "" : request.from().trim();
        if (from.isEmpty()) return new SettingFrom(null);
        if (!from.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new InvalidSettingException("The from-date must be a date (yyyy-mm-dd), or blank.");
        }
        try {
            return new SettingFrom(LocalDate.parse(from));
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("The from-date must be a date (yyyy-mm-dd), or blank.");
        }
    }

    /** The date the value is recorded from: the one given, else the sheet's today. */
    public LocalDate on(Sheet sheet) {
        return date == null ? sheet.todayDate() : date;
    }

    /** An audit record's fields followed by from=<date> when one was given. */
    public String[] after(String... fields) {
        if (date == null) return fields;
        String[] out = java.util.Arrays.copyOf(fields, fields.length + 1);
        out[fields.length] = "from=" + date;
        return out;
    }
}
