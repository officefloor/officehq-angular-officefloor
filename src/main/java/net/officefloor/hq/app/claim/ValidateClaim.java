package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add or edit of a claim before anything is written: a loaded sheet, a signed-in user,
 * an amount of 0.00 or more with at most two decimals, a date as yyyy-mm-dd (blank for the sheet's
 * today) and a note of at most 1000 characters. Publishes the checked values for the later steps.
 */
public class ValidateClaim {

    /** Digits, optionally with one to two decimals; no sign, so a negative amount is refused. */
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimRequest request,
            ClaimRepository repository, Out<ValidClaim> body) throws InvalidClaimException {
        body.set(check(sheetId, request, repository));
    }

    /** The checks of an add or edit of a claim, shared with the quick-add: the checked values. */
    static ValidClaim check(String sheetId, ClaimRequest request, ClaimRepository repository)
            throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String amount = request == null || request.amount() == null ? "" : request.amount().trim();
        String date = request == null || request.date() == null ? "" : request.date().trim();
        String note = request == null || request.note() == null ? "" : request.note().strip();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        if (amount.isEmpty()) {
            throw new InvalidClaimException("Enter an amount.");
        }
        if (!AMOUNT.matcher(amount).matches()) {
            throw new InvalidClaimException("Enter an amount of 0.00 or more, with at most two decimals.");
        }
        LocalDate day = null;
        if (!date.isEmpty()) {
            try {
                day = LocalDate.parse(date);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("Enter the date as yyyy-mm-dd.");
            }
        }
        if (note.length() > 1000) {
            throw new InvalidClaimException("A note can be at most 1000 characters.");
        }
        return new ValidClaim(id, by, new BigDecimal(amount).setScale(2), day, note);
    }
}
