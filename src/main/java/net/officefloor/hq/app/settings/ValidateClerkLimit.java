package net.officefloor.hq.app.settings;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClerkLimit {
    private static final Pattern LIMIT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");

    public void validate(@RequestBody @Valid ClerkLimitRequest request, Out<ValidClerkLimit> body)
            throws InvalidSettingException {
        String text = request.clerkLimit() == null ? "" : request.clerkLimit().trim();
        BigDecimal limit = null;
        if (!text.isEmpty()) {
            if (!LIMIT.matcher(text).matches()) {
                throw new InvalidSettingException(
                        "The clerk limit must be 0.00 or more with up to two decimals, or blank for no limit.");
            }
            limit = new BigDecimal(text).setScale(2);
        }
        body.set(new ValidClerkLimit(request.user().trim(), limit));
    }
}
