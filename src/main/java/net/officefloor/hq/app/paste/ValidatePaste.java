package net.officefloor.hq.app.paste;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimRules;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Split a paste into its lines and check each by the claim form's rules before anything is written. */
public class ValidatePaste {
    private static final java.util.regex.Pattern REF = java.util.regex.Pattern.compile("(.*\\S) #(\\S+)\\s*");

    public void validate(@RequestBody PasteRequest request, Out<PasteLines> lines) throws InvalidSheetRequestException {
        String text = request == null || request.text() == null ? "" : request.text();
        String[] raw = text.split("\r?\n|\r", -1);
        List<PasteLine> checked = new ArrayList<>();
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] parts = line.split(",", 4);
            if (parts.length < 2) {
                throw new InvalidSheetRequestException("Line " + number + ": enter name,amount,date,note.");
            }
            String name = parts[0].trim();
            if (name.isEmpty()) {
                throw new InvalidSheetRequestException("Line " + number + ": enter a name.");
            }
            String date = parts.length > 2 ? parts[2] : "";
            String note = parts.length > 3 ? parts[3] : "";
            // a note ending ` #<reference>` gives the claim's reference: that part is not the note
            String ref = null;
            java.util.regex.Matcher m = REF.matcher(note);
            if (m.matches()) {
                note = m.group(1);
                ref = m.group(2);
            }
            try {
                checked.add(new PasteLine(number, name,
                        ClaimRules.check(new ClaimRequest(parts[1], date, note, null, ref))));
            } catch (InvalidSheetRequestException e) {
                throw new InvalidSheetRequestException("Line " + number + ": " + e.getMessage());
            }
        }
        if (checked.isEmpty()) {
            throw new InvalidSheetRequestException("Paste at least one line of name,amount,date,note.");
        }
        lines.set(new PasteLines(checked));
    }
}
