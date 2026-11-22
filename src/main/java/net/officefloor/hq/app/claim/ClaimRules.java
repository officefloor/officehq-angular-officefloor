package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.SheetRepository;

/** The rules a claim's add or change must meet: a sheet that exists, someone signed in, an amount, a date, a note. */
public final class ClaimRules {
    /** An optional minus (a correction), at most two decimals (and at most 12 whole digits, as stored). */
    private static final Pattern AMOUNT = Pattern.compile("^-?(\\d{1,12}(\\.\\d{0,2})?|\\.\\d{1,2})$");
    private static final Pattern CORRECTS = Pattern.compile("^\\S{1,250}$");
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private ClaimRules() {
    }

    /** Refuse a reference already used by another claim on the sheet (compared without regard to case); null is no reference. */
    static void refuseUsedRef(ClaimRepository claims, String sheetId, String ref, Long except) throws InvalidClaimException {
        if (ref != null && claims.refUsed(sheetId, ref, except)) {
            throw new InvalidClaimException("The reference " + ref + " is already used on the sheet");
        }
    }

    public static ClaimChange check(String sheetId, ClaimRequest request, SheetRepository sheets)
            throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        String amount = request.amount() == null ? "" : request.amount().trim();
        if (amount.isEmpty()) {
            throw new InvalidClaimException("An amount is required");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidClaimException("The amount must be a number with at most two decimals");
        }
        LocalDate date = null;
        String rawDate = request.date() == null ? "" : request.date().trim();
        if (!rawDate.isEmpty()) {
            if (!DATE.matcher(rawDate).matches()) {
                throw new InvalidClaimException("The date must be yyyy-mm-dd");
            }
            try {
                date = LocalDate.parse(rawDate);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("The date must be yyyy-mm-dd");
            }
        }
        String note = request.note() == null ? "" : request.note().trim();
        if (note.length() > 1000) {
            throw new InvalidClaimException("A note is at most 1000 characters");
        }
        BigDecimal value = new BigDecimal(amount).setScale(2);
        String corrects = null;
        if (value.signum() < 0) {
            String raw = request.corrects() == null ? "" : request.corrects().trim();
            if (raw.isEmpty()) {
                throw new InvalidClaimException("A negative amount is a correction: name the number of the settled claim it corrects");
            }
            if (!CORRECTS.matcher(raw).matches()) {
                throw new InvalidClaimException("The claim it corrects must be a claim number");
            }
            corrects = raw;
        }
        String ref = request.ref() == null ? "" : request.ref().trim();
        if (ref.length() > 250) {
            throw new InvalidClaimException("A reference is at most 250 characters");
        }
        return new ClaimChange(id, request.user().trim(), value, date, note, corrects, ref.isEmpty() ? null : ref,
                tags(request.tags()));
    }

    /** The tags of a comma separated text: each trimmed and lower-cased, blanks and repeats dropped, sorted and
     *  joined by commas; null when there are none. */
    static String tags(String raw) throws InvalidClaimException {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        java.util.TreeSet<String> tags = new java.util.TreeSet<>();
        for (String t : raw.split(",")) {
            String tag = t.trim().toLowerCase(java.util.Locale.ROOT);
            if (tag.length() > 250) {
                throw new InvalidClaimException("A tag is at most 250 characters");
            }
            if (!tag.isEmpty()) {
                tags.add(tag);
            }
        }
        String joined = String.join(",", tags);
        if (joined.length() > 2000) {
            throw new InvalidClaimException("A claim's tags are at most 2000 characters together");
        }
        return tags.isEmpty() ? null : joined;
    }
}
