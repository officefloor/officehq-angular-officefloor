package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate an approver (a user name of at most 200 characters, without spaces; blank clears it) before anything is written. */
public class ValidateApprover {
    public void validate(@RequestBody(required = false) ApproverRequest request, Out<ApproverFields> fields)
            throws InvalidSheetRequestException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.length() > 200) {
            throw new InvalidSheetRequestException("An approver's name is at most 200 characters.");
        }
        if (user.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidSheetRequestException("An approver's name cannot contain spaces.");
        }
        fields.set(new ApproverFields(user.isEmpty() ? null : user));
    }
}
