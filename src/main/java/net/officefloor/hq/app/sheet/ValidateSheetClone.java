package net.officefloor.hq.app.sheet;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the clone's body: the user and the (trimmed) id the clone is made as, which must be given. */
public class ValidateSheetClone {
    public void validate(@RequestBody @Valid SheetCloneRequest request, Out<SheetCloneRequest> body)
            throws InvalidCloneException {
        String to = request.toSheet() == null ? "" : request.toSheet().trim();
        if (to.isEmpty()) {
            throw new InvalidCloneException("Enter the id of the sheet to clone to.");
        }
        body.set(new SheetCloneRequest(request.user().trim(), to));
    }
}
