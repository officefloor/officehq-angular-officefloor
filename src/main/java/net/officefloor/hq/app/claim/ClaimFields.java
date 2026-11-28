package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.sheet.InvalidSheetException;

/** Checks a claim's fields; a refused field writes nothing. */
public final class ClaimFields {
    private ClaimFields() {
    }

    /** The amount: required, a number with at most two decimals; negative only for a correction. */
    public static BigDecimal amount(ClaimRequest request) throws InvalidSheetException {
        String raw = request == null || request.amount() == null ? "" : request.amount().trim();
        if (raw.isEmpty()) throw new InvalidSheetException("Enter an amount.");
        if (!raw.matches("-?\\d{1,12}(\\.\\d{1,2})?"))
            throw new InvalidSheetException("Enter an amount with at most two decimals.");
        return new BigDecimal(raw).setScale(2);
    }

    /**
     * The number of the claim a correction corrects: a negative amount must name, by number, a SETTLED
     * claim of the same person; any other amount must name none. Null for a claim that is not a correction.
     */
    public static String corrects(ClaimRequest request, BigDecimal amount, String sheetId, long personId,
            ClaimRepository claims) throws InvalidSheetException {
        return corrects(request, amount, sheetId, personId, claims, null);
    }

    /**
     * As {@link #corrects(ClaimRequest, BigDecimal, String, long, ClaimRepository)}, leaving the claim
     * {@code except} (the one being edited; null: none) out of the corrections already made.
     */
    public static String corrects(ClaimRequest request, BigDecimal amount, String sheetId, long personId,
            ClaimRepository claims, Long except) throws InvalidSheetException {
        String raw = request == null || request.corrects() == null ? "" : request.corrects().trim();
        if (amount.signum() >= 0) {
            if (!raw.isEmpty())
                throw new InvalidSheetException("Only a correction (a negative amount) names a claim it corrects.");
            return null;
        }
        if (raw.isEmpty())
            throw new InvalidSheetException("A negative amount is a correction: name the settled claim it corrects.");
        if (!raw.matches("\\S{1,220}")) throw new InvalidSheetException("Name the corrected claim by its number.");
        String number = raw;
        ClaimResponse corrected = claims.findByNumber(sheetId, number);
        if (corrected == null || corrected.personId() != personId)
            throw new InvalidSheetException("This person has no claim numbered " + number + ".");
        if (!"SETTLED".equals(corrected.status()))
            throw new InvalidSheetException("Claim " + number + " is " + corrected.status() + "; only a settled claim can be corrected.");
        withinRemaining(sheetId, corrected, amount, except, claims);
        return number;
    }

    /**
     * Refuses a correction of {@code amount} (negative) larger than what remains of the corrected claim: its
     * amount less the corrections already made against it (VOID or DELETED ones, and {@code except}, left out).
     */
    public static void withinRemaining(String sheetId, ClaimResponse corrected, BigDecimal amount, Long except,
            ClaimRepository claims) throws InvalidSheetException {
        BigDecimal remaining = new BigDecimal(corrected.amount());
        for (ClaimResponse c : claims.ofPerson(sheetId, corrected.personId())) {
            if (!corrected.number().equals(c.corrects())) continue;
            if (except != null && c.id() == except) continue;
            if ("VOID".equals(c.status()) || "DELETED".equals(c.status())) continue;
            remaining = remaining.add(new BigDecimal(c.amount()));
        }
        if (amount.negate().compareTo(remaining) > 0)
            throw new InvalidSheetException("The correction exceeds what remains of claim " + corrected.number()
                    + ": " + remaining.max(BigDecimal.ZERO).setScale(2).toPlainString() + ".");
    }

    /** The date: yyyy-mm-dd, or the sheet's today when left blank. */
    public static LocalDate date(ClaimRequest request, LocalDate today) throws InvalidSheetException {
        String raw = request == null || request.date() == null ? "" : request.date().trim();
        if (raw.isEmpty()) return today;
        if (!raw.matches("\\d{4}-\\d{2}-\\d{2}")) throw new InvalidSheetException("Enter the date as yyyy-mm-dd.");
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter a real date.");
        }
    }

    /** The note: may be empty. */
    public static String note(ClaimRequest request) throws InvalidSheetException {
        String note = request == null || request.note() == null ? "" : request.note().trim();
        if (note.length() > 1000) throw new InvalidSheetException("The note is too long.");
        return note;
    }

    /**
     * The external reference, surrounding spaces removed: null when blank; refused when another claim on
     * the sheet (other than {@code except}) already has it, without regard to case.
     */
    public static String ref(String raw, String sheetId, Long except, ClaimRepository claims) throws InvalidSheetException {
        String ref = raw == null ? "" : raw.trim();
        if (ref.isEmpty()) return null;
        if (ref.length() > 220) throw new InvalidSheetException("The reference is too long.");
        if (claims.refUsed(sheetId, ref, except))
            throw new InvalidSheetException("The reference " + ref + " is already used on the sheet.");
        return ref;
    }

    /** The audit suffix for a reference: " ref=<reference>", or nothing when there is none. */
    public static String refAudit(String ref) {
        return ref == null ? "" : " ref=" + ref;
    }

    /**
     * The tags: comma separated, each trimmed and lower-cased, blanks and repeats dropped, sorted; empty when
     * none are given.
     */
    public static java.util.List<String> tags(String raw) throws InvalidSheetException {
        java.util.TreeSet<String> tags = new java.util.TreeSet<>();
        if (raw != null)
            for (String t : raw.split(",")) {
                String tag = t.trim().toLowerCase(java.util.Locale.ROOT);
                if (tag.isEmpty()) continue;
                if (tag.length() > 100) throw new InvalidSheetException("A tag is too long.");
                tags.add(tag);
            }
        if (String.join(",", tags).length() > 2000) throw new InvalidSheetException("There are too many tags.");
        return java.util.List.copyOf(tags);
    }

    /** The audit suffix for tags: " tags=<comma separated, sorted>", or nothing when there are none. */
    public static String tagsAudit(java.util.List<String> tags) {
        return tags == null || tags.isEmpty() ? "" : " tags=" + String.join(",", tags);
    }
}
