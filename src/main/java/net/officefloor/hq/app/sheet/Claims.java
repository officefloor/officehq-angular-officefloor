package net.officefloor.hq.app.sheet;

import java.util.List;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** Checks a claim's fields; a refusal throws and nothing is written. */
final class Claims {

    /**
     * After a claim was added (and its CLAIM_ADDED line written): when a soft-closed period contains the due-by it
     * was fixed with,
     * mark it a late entry and write LATE_ENTRY naming it.
     */
    static void lateEntry(String id, String user, SheetStore store, net.officefloor.hq.app.Audit audit,
            long personId, String person, java.math.BigDecimal amount, java.time.LocalDate date) {
        if (store.softClosedAt(id, store.dueByFor(id, personId, date))) {
            store.markLatestLateEntry(id);
            audit.record(AuditLines.line("LATE_ENTRY", id, user, "person=" + person,
                    "amount=" + amount.toPlainString(), "date=" + date));
        }
    }
    private static final Pattern AMOUNT = Pattern.compile("-?\\d{1,12}(\\.\\d{1,2})?");

    private Claims() {
    }

    /** The amount: a number with up to two decimals; a negative one is a correction. */
    static BigDecimal amount(ClaimRequest request) throws InvalidSheetException {
        String text = request == null || request.amount() == null ? "" : request.amount().trim();
        if (text.isEmpty()) {
            throw new InvalidSheetException("An amount is required.");
        }
        if (!AMOUNT.matcher(text).matches()) {
            throw new InvalidSheetException("The amount must be a number with at most two decimals.");
        }
        return new BigDecimal(text).setScale(2);
    }

    /** The date, or the sheet's today when blank. */
    static LocalDate date(ClaimRequest request, LocalDate today) throws InvalidSheetException {
        String text = request == null || request.date() == null ? "" : request.date().trim();
        if (text.isEmpty()) {
            return today;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("The date must be a date (yyyy-mm-dd).");
        }
    }

    /** The external reference, surrounding spaces removed; null when blank (no reference). */
    static String ref(ClaimRequest request) throws InvalidSheetException {
        String ref = request == null || request.ref() == null ? "" : request.ref().strip();
        if (ref.isEmpty()) {
            return null;
        }
        if (ref.length() > 200) {
            throw new InvalidSheetException("A reference must be at most 200 characters.");
        }
        return ref;
    }

    /**
     * The tags: the comma separated text split, each trimmed and lower-cased, blanks and repeats dropped,
     * sorted; null when the request gives no tags field (an edit then keeps the claim's tags).
     */
    static List<String> tags(ClaimRequest request) throws InvalidSheetException {
        return parseTags(request == null ? null : request.tags());
    }

    /** Comma separated tags parsed as {@link #tags(ClaimRequest)} does; null when the text is null. */
    static List<String> parseTags(String text) throws InvalidSheetException {
        if (text == null) {
            return null;
        }
        java.util.TreeSet<String> tags = new java.util.TreeSet<>();
        for (String t : text.split(",")) {
            String tag = t.strip().toLowerCase(java.util.Locale.ROOT);
            if (tag.isEmpty()) {
                continue;
            }
            if (tag.length() > 200) {
                throw new InvalidSheetException("A tag must be at most 200 characters.");
            }
            tags.add(tag);
        }
        if (String.join(",", tags).length() > 2000) {
            throw new InvalidSheetException("The tags must be at most 2000 characters in all.");
        }
        return List.copyOf(tags);
    }

    /** Refuse a reference already used on the sheet (without regard to case) by a claim other than {@code except}. */
    static void checkRef(String id, String ref, long except, SheetStore store) throws InvalidSheetException {
        if (ref != null && store.refUsed(id, ref, except)) {
            throw new InvalidSheetException("The reference " + ref + " is already used on this sheet.");
        }
    }

    static String note(ClaimRequest request) throws InvalidSheetException {
        String note = request == null || request.note() == null ? "" : request.note().strip();
        if (note.length() > 2000) {
            throw new InvalidSheetException("A note must be at most 2000 characters.");
        }
        return note;
    }

    /**
     * The number of the claim a correction corrects: required for a negative amount, and it must be a
     * SETTLED claim of the same person on the sheet; refused for any other amount. Null for a claim that is
     * not a correction.
     */
    static String corrects(ClaimRequest request, BigDecimal amount, String sheetId, long personId, SheetStore store)
            throws InvalidSheetException {
        return corrects(request, amount, sheetId, personId, store, -1);
    }

    /**
     * As {@link #corrects(ClaimRequest, BigDecimal, String, long, SheetStore)}, and a correction may not exceed
     * what remains of the claim it corrects; {@code exceptClaimId} is the claim being edited (-1 for a new one).
     */
    static String corrects(ClaimRequest request, BigDecimal amount, String sheetId, long personId, SheetStore store,
            long exceptClaimId) throws InvalidSheetException {
        String text = request == null || request.corrects() == null ? "" : request.corrects().trim();
        if (amount.signum() >= 0) {
            if (!text.isEmpty()) {
                throw new InvalidSheetException("Only a correction (a negative amount) names a claim it corrects.");
            }
            return null;
        }
        if (text.isEmpty()) {
            throw new InvalidSheetException("A correction must name, by number, the settled claim it corrects.");
        }
        String number = text;
        if (!number.matches("\\d+|.+-\\d+")) {
            throw new InvalidSheetException("The claim corrected must be given by its number.");
        }
        if (!store.isSettledClaimOf(sheetId, personId, number)) {
            throw new InvalidSheetException("Claim " + number + " is not a settled claim of this person.");
        }
        BigDecimal remaining = store.correctableRemaining(sheetId, personId, number, exceptClaimId);
        if (amount.negate().compareTo(remaining) > 0) {
            throw new InvalidSheetException("A correction may not exceed what remains of claim " + number + " ("
                    + remaining.setScale(2).toPlainString() + ").");
        }
        return number;
    }

    /** An id taken from the path; refused with {@code what} when not a number. */
    static long id(String text, String what) throws InvalidSheetException {
        try {
            return Long.parseLong(text == null ? "" : text.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetException(what);
        }
    }
}
