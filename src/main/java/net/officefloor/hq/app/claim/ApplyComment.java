package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Add a comment to the end of the claim's comments, kept with the user who wrote it and the sheet's today. */
public class ApplyComment {

    public void apply(@Val CommentText text, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            HttpServletRequest http) {
        claim.addComment(Audit.user(http) + " on " + sheet.getToday() + ": " + text.value());
        repository.save(claim);
    }
}
