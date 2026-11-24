package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** A validated claim body: amount in cents (negative for a correction), date, trimmed note, user,
 *  and the number of the claim a correction corrects (null when not a correction), and its trimmed external reference (null when none),
 *  and its tags: trimmed, lower-cased, without repeats, sorted and comma joined (null when none). */
public record ClaimInput(long cents, LocalDate date, String note, String user, String corrects, String ref, String tags) {

    private static final Pattern AMOUNT = Pattern.compile("-?\\d{1,10}(\\.\\d{1,2})?");

    /** Validate the body; a blank date takes {@code today} (the sheet's today). */
    public static ClaimInput of(ClaimRequest request, LocalDate today) throws InvalidClaimException {
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        String date = request == null || request.date() == null ? "" : request.date().trim();
        String note = request == null || request.note() == null ? "" : request.note().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String corrects = request == null || request.corrects() == null ? "" : request.corrects().trim();
        String ref = request == null || request.ref() == null ? "" : request.ref().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (amount.isEmpty()) throw new InvalidClaimException("Enter an amount.");
        if (!AMOUNT.matcher(amount).matches())
            throw new InvalidClaimException("Enter an amount with up to two decimals.");
        boolean negative = amount.startsWith("-");
        String[] parts = (negative ? amount.substring(1) : amount).split("\\.");
        long cents = Long.parseLong(parts[0]) * 100;
        if (parts.length > 1) cents += Long.parseLong(parts[1].length() == 1 ? parts[1] + "0" : parts[1]);
        if (negative) cents = -cents;
        String corrected = null;
        if (cents < 0) {
            if (corrects.isEmpty())
                throw new InvalidClaimException("A negative amount is a correction; name the settled claim it corrects.");
            if (corrects.length() > 250 || !corrects.matches("\\d{1,18}|\\S(.*\\S)?-\\d{1,18}"))
                throw new InvalidClaimException("Name the claim corrected by its number.");
            corrected = corrects;
        } else if (!corrects.isEmpty()) {
            throw new InvalidClaimException("Only a negative amount can correct a claim.");
        }
        LocalDate d;
        if (date.isEmpty()) {
            d = today;
        } else {
            try {
                d = LocalDate.parse(date);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("Enter a date as yyyy-mm-dd.");
            }
        }
        if (note.length() > 1000) throw new InvalidClaimException("The note is too long.");
        if (ref.length() > 255) throw new InvalidClaimException("The reference is too long.");
        String tags = tags(request == null ? null : request.tags());
        if (tags != null && tags.length() > 1000) throw new InvalidClaimException("The tags are too long.");
        return new ClaimInput(cents, d, note, user, corrected, ref.isEmpty() ? null : ref, tags);
    }

    /** Comma separated tags, each trimmed and lower-cased, repeats and blanks dropped, sorted and
     *  joined by commas; null when none is given. */
    static String tags(String raw) throws InvalidClaimException {
        if (raw == null) return null;
        java.util.TreeSet<String> out = new java.util.TreeSet<>();
        for (String t : raw.split(",")) {
            String tag = t.trim().toLowerCase(java.util.Locale.ROOT);
            if (tag.isEmpty()) continue;
            if (tag.length() > 100) throw new InvalidClaimException("A tag is too long.");
            out.add(tag);
        }
        return out.isEmpty() ? null : String.join(",", out);
    }
}
