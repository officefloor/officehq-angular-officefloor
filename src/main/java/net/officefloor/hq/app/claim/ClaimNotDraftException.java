package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;

/** An edit of a claim that is no longer a draft; answered 409 with the message. */
public class ClaimNotDraftException extends InvalidSheetRequestException {
    private static final long serialVersionUID = 1L;

    public ClaimNotDraftException() {
        super("Only a draft claim can be edited; void it and add a new one.");
    }
}
