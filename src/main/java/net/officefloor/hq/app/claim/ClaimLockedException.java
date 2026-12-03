package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;

/** An edit of a claim whose editor another user holds open; answered 409 with the message. */
public class ClaimLockedException extends InvalidSheetRequestException {
    private static final long serialVersionUID = 1L;

    public ClaimLockedException(String holder) {
        super("The claim is being edited by " + holder + ".");
    }
}
