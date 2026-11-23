package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind a comment's text and check it is not empty (once trimmed) before anything is loaded. */
public class ValidateComment {

    public void validate(@RequestBody CommentRequest request, Out<CommentText> textOut) throws InvalidClaimException {
        String text = request == null || request.text() == null ? ""
                : request.text().replaceAll("[\\r\\n]+", " ").trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("A comment cannot be empty.");
        }
        textOut.set(new CommentText(text));
    }
}
