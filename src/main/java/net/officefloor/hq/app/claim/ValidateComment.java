package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the comment's text from the body, trimmed; an empty comment is refused. */
public class ValidateComment {
    public void validate(@RequestBody(required = false) CommentRequest request, Out<CommentRequest> body)
            throws InvalidClaimException {
        String text = request == null || request.text() == null ? "" : request.text().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("A comment cannot be empty.");
        }
        body.set(new CommentRequest(text));
    }
}
