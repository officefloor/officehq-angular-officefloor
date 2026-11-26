package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a transfer: it must name the sheet the person goes to (1 to 200 characters). */
public class ValidateTransfer {
    public void validate(@RequestBody TransferRequest request, Out<ValidTransfer> transfer)
            throws InvalidPersonException {
        String to = request == null || request.toSheet() == null ? "" : request.toSheet().trim();
        if (to.isEmpty() || to.length() > 200) {
            throw new InvalidPersonException("Enter the id of the sheet to transfer to");
        }
        transfer.set(new ValidTransfer(to));
    }
}
