package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a clone: it must name the sheet the clone is made on (1 to 200 characters). */
public class ValidateClone {
    public void validate(@RequestBody CloneRequest request, Out<ValidClone> clone) throws CloneRefusedException {
        String to = request == null || request.toSheet() == null ? "" : request.toSheet().trim();
        if (to.isEmpty() || to.length() > 200) {
            throw new CloneRefusedException("Enter the id of the sheet to clone to");
        }
        clone.set(new ValidClone(to));
    }
}
