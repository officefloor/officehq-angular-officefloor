package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate that the sheet to transfer to is entered before anything is written. */
public class ValidateTransfer {
    public void validate(@RequestBody(required = false) TransferRequest request, Out<TransferFields> fields)
            throws InvalidSheetRequestException {
        String to = request == null || request.toSheet() == null ? "" : request.toSheet().trim();
        if (to.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the id of the sheet to transfer to.");
        }
        if (to.length() > 200) {
            throw new InvalidSheetRequestException("Enter a sheet id of at most 200 characters.");
        }
        fields.set(new TransferFields(to));
    }
}
