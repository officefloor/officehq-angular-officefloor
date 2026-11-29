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
 * an amount with at most two decimals (a negative one only with the number of the claim it corrects), a date as yyyy-mm-dd (blank for the sheet's
 * today) and a note of at most 1000 characters. Publishes the checked values for the later steps.
 */
public class ValidateClaim {

    /** Digits, optionally with one to two decimals, optionally signed with a minus (a correction). */
    private static final Pattern AMOUNT = Pattern.compile("-?\\d{1,13}(\\.\\d{1,2})?");

    /** A claim number: 1 or more, digits only (sheet-wide), or a period's (or X) number: <name>-<n>. */
    private static final Pattern NUMBER = Pattern.compile("\\d{1,9}|\\S.{0,199}-\\d{1,9}");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            ClaimRepository repository, Out<ValidClaim> body) throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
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
        String corrects = request == null || request.corrects() == null ? "" : request.corrects().trim();
        String ref = request == null || request.ref() == null ? "" : request.ref().strip();
        String tags = Tags.normalise(request == null ? null : request.tags());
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
            throw new InvalidClaimException("Enter an amount with at most two decimals.");
        }
        BigDecimal value = new BigDecimal(amount).setScale(2);
        String number = null;
        if (!corrects.isEmpty()) {
            if (!NUMBER.matcher(corrects).matches()
                    || Integer.parseInt(corrects.substring(corrects.lastIndexOf('-') + 1)) < 1) {
                throw new InvalidClaimException("Enter the number of the claim this corrects as a whole number.");
            }
            number = corrects.matches("\\d+") ? String.valueOf(Integer.parseInt(corrects)) : corrects;
        }
        if (value.signum() < 0 && number == null) {
            throw new InvalidClaimException(
                    "A negative amount is a correction: name the number of the settled claim it corrects.");
        }
        if (value.signum() >= 0 && number != null) {
            throw new InvalidClaimException("Only a correction (a negative amount) names a claim it corrects.");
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
        if (ref.length() > 200) {
            throw new InvalidClaimException("A reference can be at most 200 characters.");
        }
        if (tags != null && tags.length() > 2000) {
            throw new InvalidClaimException("Tags can be at most 2000 characters.");
        }
        return new ValidClaim(id, by, value, day, note, number, ref.isEmpty() ? null : ref, tags);
    }
}
