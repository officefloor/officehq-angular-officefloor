package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a claim comment: trimmed, not blank, at most 2000 characters. */
public class ValidateComment {
    public void validate(@RequestBody CommentRequest request, Out<ValidComment> comment)
            throws InvalidClaimException {
        String text = request == null || request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("Enter a comment");
        }
        if (text.length() > 2000) {
            throw new InvalidClaimException("A comment is at most 2000 characters");
        }
        comment.set(new ValidComment(text));
    }
}
