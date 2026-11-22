package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.List;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind a paste and check every line with the claim form's rules. A line is name,amount,date,note:
 * the date may be blank (the sheet's today), the note may be absent and may hold commas, and may end in " #<reference>" (the claim's
 * reference, not part of the note; a reference given twice in the paste refuses it). Blank
 * lines are skipped; a paste with no line is refused.
 */
public class ValidatePasteClaims {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PasteClaimsRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<PasteClaimsChange> out) throws InvalidClaimException {
        PasteClaimsRequest r = request == null ? new PasteClaimsRequest(null, null) : request;
        // the sheet and the user, checked once before the lines
        ClaimRules.check(sheetId, new ClaimRequest(r.user(), "0", "", "", "", "", ""), sheets);
        String text = r.text() == null ? "" : r.text();
        List<PasteClaimsChange.Line> lines = new ArrayList<>();
        Set<String> refs = new HashSet<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) {
                continue;
            }
            int number = i + 1;
            String[] f = raw[i].split(",", 4);
            String name = f[0].trim();
            if (name.isEmpty()) {
                throw new InvalidClaimException("Line " + number + ": a name is required");
            }
            String amount = f.length > 1 ? f[1] : "";
            String date = f.length > 2 ? f[2] : "";
            String note = (f.length > 3 ? f[3] : "").trim();
            // " #<reference>" at the end of the note is the claim's reference, not part of its note
            String ref = "";
            int hash = note.lastIndexOf(" #");
            if (hash >= 0 && !note.substring(hash + 2).isBlank()) {
                ref = note.substring(hash + 2).trim();
                note = note.substring(0, hash);
            }
            ClaimChange claim;
            try {
                claim = ClaimRules.check(sheetId, new ClaimRequest(r.user(), amount, date, note, "", ref, ""), sheets);
                if (claim.ref() != null && !refs.add(claim.ref().toLowerCase(Locale.ROOT))) {
                    throw new InvalidClaimException("The reference " + claim.ref() + " is given twice in the paste");
                }
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException("Line " + number + ": " + e.getMessage());
            }
            lines.add(new PasteClaimsChange.Line(number, name, claim));
        }
        if (lines.isEmpty()) {
            throw new InvalidClaimException("Paste at least one line of name,amount,date,note");
        }
        if (settings.isViewer(sheetId, request == null ? null : request.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        out.set(new PasteClaimsChange(sheetId.trim(), r.user().trim(), List.copyOf(lines)));
    }
}
