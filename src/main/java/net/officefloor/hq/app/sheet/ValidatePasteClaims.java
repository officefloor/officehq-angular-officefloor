package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates a paste of claims: each non-blank line is {@code name,amount,date,note} — split at its first three
 * commas, so the note may hold commas; the date and note may be blank or absent — with a name (at most 200
 * characters) and a claim passing exactly the claim form's rules. At least one line is required.
 */
public class ValidatePasteClaims {
    public void validate(@RequestBody PasteClaimsRequest request, Out<ValidPaste> paste)
            throws InvalidClaimException {
        String text = request == null || request.text() == null ? "" : request.text();
        List<PastedClaim> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            String[] f = line.split(",", 4);
            String name = f[0].trim();
            String where = "Line " + (i + 1) + ": ";
            if (name.isEmpty()) {
                throw new InvalidClaimException(where + "Enter a name");
            }
            if (name.length() > 200) {
                throw new InvalidClaimException(where + "A name must be at most 200 characters");
            }
            try {
                lines.add(new PastedClaim(name, ClaimRules.check(f.length > 1 ? f[1] : null,
                        f.length > 2 ? f[2] : null, f.length > 3 ? f[3] : null, null)));
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException(where + e.getMessage());
            }
        }
        if (lines.isEmpty()) {
            throw new InvalidClaimException("Paste at least one line of name,amount,date,note");
        }
        paste.set(new ValidPaste(lines));
    }
}
