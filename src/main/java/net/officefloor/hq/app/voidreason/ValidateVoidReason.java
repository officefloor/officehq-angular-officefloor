package net.officefloor.hq.app.voidreason;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a void reason before anything is written: trimmed, not blank (a repeat is refused on save). */
public class ValidateVoidReason {
    public void validate(@RequestBody VoidReasonRequest request, Out<String> reason)
            throws InvalidSheetRequestException {
        String t = request == null || request.reason() == null ? "" : request.reason().trim();
        if (t.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a void reason.");
        }
        if (t.length() > 2000) {
            throw new InvalidSheetRequestException("A void reason is at most 2000 characters.");
        }
        reason.set(t);
    }
}
