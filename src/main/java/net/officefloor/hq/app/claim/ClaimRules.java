package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;

/** The claim form's rules, shared by every way a claim is added or changed. */
public final class ClaimRules {
    private ClaimRules() {
    }

    private static final Pattern AMOUNT = Pattern.compile("-?\\d{1,12}(\\.\\d{1,2})?");
    private static final Pattern CORRECTS = Pattern.compile("\\S{1,250}");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    /** The claim form's rules: the fields once valid, else refused. */
    public static ClaimFields check(ClaimRequest request) throws InvalidSheetRequestException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        if (amount.isEmpty()) {
            throw new InvalidSheetRequestException("Enter an amount.");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidSheetRequestException("Enter an amount with up to two decimals (negative for a correction).");
        }
        String rawDate = request.date() == null ? "" : request.date().trim();
        LocalDate date = null;
        if (!rawDate.isEmpty()) {
            try {
                date = LocalDate.parse(rawDate, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
            }
        }
        String note = request.note() == null ? "" : request.note();
        if (note.length() > 2000) {
            throw new InvalidSheetRequestException("Enter a note of at most 2000 characters.");
        }
        BigDecimal value = new BigDecimal(amount).setScale(2);
        String rawCorrects = request.corrects() == null ? "" : request.corrects().trim();
        String corrects = null;
        if (!rawCorrects.isEmpty()) {
            if (!CORRECTS.matcher(rawCorrects).matches()) {
                throw new InvalidSheetRequestException("Enter the number of the claim it corrects.");
            }
            // a sheet-wide number is written as digits (leading zeros dropped); a period number as <period>-<n>
            corrects = rawCorrects.matches("\\d{1,18}") ? String.valueOf(Long.parseLong(rawCorrects)) : rawCorrects;
        }
        if (value.signum() < 0 && corrects == null) {
            throw new InvalidSheetRequestException(
                    "A negative amount is a correction: enter the number of the settled claim it corrects.");
        }
        if (value.signum() >= 0 && corrects != null) {
            throw new InvalidSheetRequestException("Only a negative amount can correct a claim.");
        }
        String rawRef = request.ref() == null ? "" : request.ref().trim();
        if (rawRef.length() > 250) {
            throw new InvalidSheetRequestException("Enter a reference of at most 250 characters.");
        }
        return new ClaimFields(value, date, note, corrects, rawRef.isEmpty() ? null : rawRef, tags(request.tags()));
    }

    /** Comma separated tags: each trimmed and lower-cased, blanks and repeats dropped, sorted; null for none. */
    public static String tags(String raw) throws InvalidSheetRequestException {
        if (raw == null) {
            return null;
        }
        java.util.TreeSet<String> set = new java.util.TreeSet<>();
        for (String part : raw.split(",")) {
            String tag = part.trim().toLowerCase(java.util.Locale.ROOT);
            if (tag.length() > 100) {
                throw new InvalidSheetRequestException("Enter tags of at most 100 characters each.");
            }
            if (!tag.isEmpty()) {
                set.add(tag);
            }
        }
        String joined = String.join(",", set);
        if (joined.length() > 2000) {
            throw new InvalidSheetRequestException("Enter fewer tags.");
        }
        return set.isEmpty() ? null : joined;
    }
}
