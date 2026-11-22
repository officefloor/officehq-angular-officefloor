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
    private static final Pattern CORRECTS = Pattern.compile("^\\d{1,15}$");
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    private ClaimRules() {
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
        Long corrects = null;
        if (value.signum() < 0) {
            String raw = request.corrects() == null ? "" : request.corrects().trim();
            if (raw.isEmpty()) {
                throw new InvalidClaimException("A negative amount is a correction: name the number of the settled claim it corrects");
            }
            if (!CORRECTS.matcher(raw).matches()) {
                throw new InvalidClaimException("The claim it corrects must be a claim number");
            }
            corrects = Long.parseLong(raw);
        }
        return new ClaimChange(id, request.user().trim(), value, date, note, corrects);
    }
}
