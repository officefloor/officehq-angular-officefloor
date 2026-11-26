package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

/** The claim form's rules, shared by every way a claim is entered (see {@link ValidateClaim}). */
public final class ClaimRules {
    private static final Pattern AMOUNT = Pattern.compile("-?\\d{1,12}(\\.\\d{1,2})?");
    private static final Pattern NUMBER = Pattern.compile("[1-9]\\d{0,8}|\\S.{0,199}-[1-9]\\d{0,8}");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    private ClaimRules() {
    }

    /** A pasted note and the reference it ends with as {@code " #<reference>"}: [note, reference or null]. */
    public static String[] splitRef(String rawNote) {
        String note = rawNote == null ? "" : rawNote.trim();
        int at = note.lastIndexOf(" #");
        if (at < 0 || note.substring(at + 2).isBlank()) {
            return new String[] { note, null };
        }
        return new String[] { note.substring(0, at).trim(), note.substring(at + 2).trim() };
    }

    /** The claim form's rules on its raw fields (null is blank): the validated claim, or refused. */
    public static ValidClaim check(String rawAmount, String rawDate, String rawNote, String rawCorrects)
            throws InvalidClaimException {
        return check(rawAmount, rawDate, rawNote, rawCorrects, null);
    }

    /** As {@link #check(String, String, String, String)}, with an external reference (trimmed; blank is none). */
    public static ValidClaim check(String rawAmount, String rawDate, String rawNote, String rawCorrects, String rawRef)
            throws InvalidClaimException {
        return check(rawAmount, rawDate, rawNote, rawCorrects, rawRef, null);
    }

    /** A comma separated text of tags: each trimmed and lower-cased, blanks and repeats dropped, sorted. */
    public static java.util.List<String> tags(String rawTags) throws InvalidClaimException {
        java.util.TreeSet<String> tags = new java.util.TreeSet<>();
        for (String t : (rawTags == null ? "" : rawTags).split(",")) {
            String tag = t.trim().toLowerCase(java.util.Locale.ROOT);
            if (tag.isEmpty()) {
                continue;
            }
            if (tag.length() > 100) {
                throw new InvalidClaimException("A tag must be at most 100 characters");
            }
            tags.add(tag);
        }
        if (String.join(",", tags).length() > 2000) {
            throw new InvalidClaimException("The tags must be at most 2000 characters together");
        }
        return java.util.List.copyOf(tags);
    }

    /** As {@link #check(String, String, String, String, String)}, with tags (comma separated; blank is none). */
    public static ValidClaim check(String rawAmount, String rawDate, String rawNote, String rawCorrects, String rawRef,
            String rawTags) throws InvalidClaimException {
        java.util.List<String> tags = tags(rawTags);
        String ref = rawRef == null ? "" : rawRef.trim();
        if (ref.length() > 200) {
            throw new InvalidClaimException("A reference must be at most 200 characters");
        }
        String amount = rawAmount == null ? "" : rawAmount.trim();
        String date = rawDate == null ? "" : rawDate.trim();
        String note = rawNote == null ? "" : rawNote.trim();
        if (amount.isEmpty()) {
            throw new InvalidClaimException("Enter an amount");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidClaimException("An amount must be a number with at most two decimals");
        }
        LocalDate day = null;
        if (!date.isEmpty()) {
            try {
                day = LocalDate.parse(date, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("Enter a date as yyyy-mm-dd");
            }
        }
        if (note.length() > 1000) {
            throw new InvalidClaimException("A note must be at most 1000 characters");
        }
        String corrects = rawCorrects == null ? "" : rawCorrects.trim();
        BigDecimal value = new BigDecimal(amount).setScale(2);
        String number = null;
        if (!corrects.isEmpty()) {
            if (!NUMBER.matcher(corrects).matches()) {
                throw new InvalidClaimException("Enter the number of the claim corrected: a whole number, or a period number such as P1-2");
            }
            number = corrects;
        }
        if (value.signum() < 0 && number == null) {
            throw new InvalidClaimException("A negative amount is a correction: name the number of the SETTLED claim it corrects");
        }
        if (value.signum() >= 0 && number != null) {
            throw new InvalidClaimException("Only a negative amount (a correction) can name a claim it corrects");
        }
        return new ValidClaim(value, day, note, number, ref.isEmpty() ? null : ref, tags);
    }
}
