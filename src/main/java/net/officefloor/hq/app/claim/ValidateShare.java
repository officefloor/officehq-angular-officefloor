package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the person and share of a claim's new holder, and check the share is a number above 0.00 with up to
 *  two decimals before anything is loaded. */
public class ValidateShare {

    private static final Pattern SHARE = Pattern.compile("\\d+(\\.\\d{1,2})?");

    public void validate(@RequestBody ShareRequest request, Out<ShareInput> inputOut) throws InvalidClaimException {
        String person = request == null || request.personId() == null ? "" : request.personId().trim();
        long personId;
        try {
            personId = Long.parseLong(person);
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("Choose the person to share the claim with.");
        }
        String text = request.share() == null ? "" : request.share().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("Give the share percent.");
        }
        if (!SHARE.matcher(text).matches()) {
            throw new InvalidClaimException("The share must be a number with up to two decimals.");
        }
        BigDecimal share = new BigDecimal(text).setScale(2);
        if (share.signum() <= 0) {
            throw new InvalidClaimException("The share must be more than 0.00.");
        }
        inputOut.set(new ShareInput(personId, share));
    }
}
