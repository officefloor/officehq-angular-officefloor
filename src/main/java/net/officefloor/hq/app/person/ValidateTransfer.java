package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the sheet the person is transferred to from the body; refuses a blank one. */
public class ValidateTransfer {
    public void validate(@RequestBody(required = false) TransferRequest request, Out<ValidTransfer> body)
            throws InvalidPersonException {
        String raw = request == null || request.toSheetId() == null ? "" : request.toSheetId().trim();
        if (raw.isEmpty()) {
            throw new InvalidPersonException("Enter the id of the sheet to transfer to.");
        }
        if (raw.length() > 200) {
            throw new InvalidPersonException("That sheet id is too long.");
        }
        body.set(new ValidTransfer(raw));
    }
}
