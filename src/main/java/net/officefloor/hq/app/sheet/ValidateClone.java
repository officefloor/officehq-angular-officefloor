package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the id of the sheet to clone to from the body; refuses a blank or over-long one. */
public class ValidateClone {
    public void validate(@RequestBody(required = false) CloneRequest request, Out<ValidClone> body)
            throws SheetCloneRefusedException {
        String raw = request == null || request.toSheetId() == null ? "" : request.toSheetId().trim();
        if (raw.isEmpty()) {
            throw new SheetCloneRefusedException("Enter the id of the sheet to clone to.");
        }
        if (raw.length() > 200) {
            throw new SheetCloneRefusedException("That sheet id is too long.");
        }
        body.set(new ValidClone(raw));
    }
}
