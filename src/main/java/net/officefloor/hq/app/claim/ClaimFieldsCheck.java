package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/**
 * The rules every new or edited claim keeps: an amount with up to two decimals (a negative
 * one only as a correction naming the claim it corrects), a date
 * that is a real yyyy-MM-dd date (blank = the sheet's today) and a note of at most 2000 characters.
 */
public final class ClaimFieldsCheck {
    private static final Pattern AMOUNT = Pattern.compile("(-?)(\\d{1,13})(?:\\.(\\d{1,2}))?");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    private ClaimFieldsCheck() {
    }

    /** Tags as stored: each trimmed and lower-cased, blanks and repeats dropped, sorted, comma separated; null for none. */
    public static String tags(String raw) {
        if (raw == null) return null;
        java.util.TreeSet<String> set = new java.util.TreeSet<>();
        for (String t : raw.split(",")) {
            String tag = t.trim().toLowerCase(java.util.Locale.ROOT);
            if (!tag.isEmpty()) set.add(tag);
        }
        return set.isEmpty() ? null : String.join(",", set);
    }

    private static final Pattern NUMBER = Pattern.compile("\\S{1,600}");

    /** The claim's fields once checked (naming no claim it corrects); throws when one breaks a rule. */
    public static ValidClaim check(String rawAmount, String rawDate, String rawNote) throws InvalidClaimException {
        return check(rawAmount, rawDate, rawNote, null, null);
    }

    /**
     * The claim's fields once checked; throws when one breaks a rule. A negative amount is a correction: it
     * must name, by number, the claim it corrects ({@code rawCorrects}); for any other amount that is ignored.
     */
    public static ValidClaim check(String rawAmount, String rawDate, String rawNote, String rawCorrects)
            throws InvalidClaimException {
        return check(rawAmount, rawDate, rawNote, rawCorrects, null, null);
    }

    /**
     * The claim's fields once checked, with its external reference ({@code rawRef}: surrounding spaces removed, blank
     * = none, at most 600 characters); throws when one breaks a rule. Whether the reference is free on the sheet is
     * checked against the store, not here.
     */
    public static ValidClaim check(String rawAmount, String rawDate, String rawNote, String rawCorrects, String rawRef)
            throws InvalidClaimException {
        return check(rawAmount, rawDate, rawNote, rawCorrects, rawRef, null);
    }

    /**
     * The claim's fields once checked, with its tags ({@code rawTags}: comma separated, each trimmed and lower-cased,
     * blanks and repeats dropped, sorted; none = null); throws when one breaks a rule.
     */
    public static ValidClaim check(String rawAmount, String rawDate, String rawNote, String rawCorrects, String rawRef,
            String rawTags) throws InvalidClaimException {
        String tags = tags(rawTags);
        if (tags != null && tags.length() > 2000) {
            throw new InvalidClaimException("The tags are too long.");
        }
        String ref = rawRef == null ? "" : rawRef.trim();
        if (ref.length() > 600) {
            throw new InvalidClaimException("The reference is too long.");
        }
        String corrects = rawCorrects == null ? "" : rawCorrects.trim();
        String amount = rawAmount == null ? "" : rawAmount.trim();
        String date = rawDate == null ? "" : rawDate.trim();
        String note = rawNote == null ? "" : rawNote.trim();
        var m = AMOUNT.matcher(amount);
        if (!m.matches()) {
            throw new InvalidClaimException("The amount must be a number with up to two decimals.");
        }
        String fraction = m.group(3) == null ? "0" : (m.group(3) + "0").substring(0, 2);
        long cents = Long.parseLong(m.group(2)) * 100 + Long.parseLong(fraction);
        if (!m.group(1).isEmpty()) cents = -cents;
        String correctsNumber = null;
        if (cents < 0) {
            if (corrects.isEmpty()) {
                throw new InvalidClaimException("A negative amount is a correction: name the number of the settled claim it corrects.");
            }
            if (!NUMBER.matcher(corrects).matches()) {
                throw new InvalidClaimException("The claim corrected must be given by its number.");
            }
            correctsNumber = corrects;
        }
        LocalDate parsed = null;
        if (!date.isEmpty()) {
            try {
                parsed = LocalDate.parse(date, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("The date must be a date (yyyy-mm-dd).");
            }
        }
        if (note.length() > 2000) {
            throw new InvalidClaimException("The note is too long.");
        }
        return new ValidClaim(cents, parsed, note, correctsNumber, ref.isEmpty() ? null : ref, tags);
    }
}
