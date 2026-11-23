package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the clone and check a sheet to clone to is entered, before anything is loaded. */
public class ValidateClone {

    public void validate(@RequestBody CloneRequest request, Out<CloneInput> inputOut) throws CloneRefusedException {
        if (request == null || request.toSheet() == null || request.toSheet().isBlank()) {
            throw new CloneRefusedException("Enter the id of the sheet to clone to.");
        }
        inputOut.set(new CloneInput(request.toSheet().trim()));
    }
}
