package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the transfer and check a sheet to transfer to is entered, before anything is loaded. */
public class ValidateTransfer {

    public void validate(@RequestBody TransferRequest request, Out<TransferInput> inputOut)
            throws InvalidPersonException {
        if (request == null || request.toSheet() == null || request.toSheet().isBlank()) {
            throw new InvalidPersonException("Enter the id of the sheet to transfer to.");
        }
        inputOut.set(new TransferInput(request.toSheet().trim()));
    }
}
