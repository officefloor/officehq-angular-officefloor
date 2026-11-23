package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the pasted text and check every line by the claim form's rules before anything is loaded or
 *  written: a line is {@code name,amount,date,note}, the note may hold commas, the date may be blank and
 *  the note absent; a note ending in {@code " #<reference>"} gives the claim that reference. Blank lines are skipped; a paste with no line is refused. */
public class ValidatePasteClaims {

    public void validate(@RequestBody PasteClaimsRequest request, Out<PastedClaims> pasted)
            throws InvalidClaimException {
        String text = request == null || request.text() == null ? "" : request.text();
        List<PastedClaim> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] fields = line.split(",", 4);
            String name = fields[0].trim();
            if (name.isEmpty()) {
                throw new InvalidClaimException("Line " + number + ": give the name of a person on the sheet.");
            }
            if (fields.length < 2) {
                throw new InvalidClaimException("Line " + number + ": give the claim an amount.");
            }
            String date = fields.length > 2 ? fields[2] : "";
            String note = fields.length > 3 ? fields[3].trim() : "";
            String ref = "";
            int hash = note.lastIndexOf(" #");
            if (hash >= 0 && !note.substring(hash + 2).isBlank()) {
                // " #<reference>" at the end of the note is the claim's reference, not part of the note
                ref = note.substring(hash + 2);
                note = note.substring(0, hash);
            }
            ClaimInput input;
            try {
                input = ClaimChecks.check(new ClaimRequest(fields[1], date, note, "", ref, ""));
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException("Line " + number + ": " + e.getMessage());
            }
            lines.add(new PastedClaim(number, name, input));
        }
        if (lines.isEmpty()) {
            throw new InvalidClaimException("Paste at least one line of name,amount,date,note.");
        }
        pasted.set(new PastedClaims(List.copyOf(lines)));
    }
}
