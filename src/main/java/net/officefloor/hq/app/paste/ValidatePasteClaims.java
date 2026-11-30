package net.officefloor.hq.app.paste;

import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.claim.ClaimAmount;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.ClaimRefs;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks the shape of every line by the claim form's rules; no correction can be pasted. */
public class ValidatePasteClaims {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final int NOTE_MAX = 2000;

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, @RequestBody @Valid PasteClaimsRequest request, Out<ValidPasteClaims> body)
            throws InvalidClaimException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String text = request.text() == null ? "" : request.text();
        List<PasteLine> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].trim().isEmpty()) {
                continue;
            }
            lines.add(parse(i + 1, raw[i]));
        }
        java.util.Set<String> refs = new java.util.HashSet<>();
        for (PasteLine line : lines) {
            if (line.ref() != null && !refs.add(line.ref().toLowerCase(java.util.Locale.ROOT))) {
                throw refused(line.line(), ClaimRefs.refUsed(line.ref()));
            }
        }
        if (lines.isEmpty()) {
            throw new InvalidClaimException("Paste at least one line of name,amount,date,note.");
        }
        body.set(new ValidPasteClaims(request.user().trim(), List.copyOf(lines)));
    }

    private static PasteLine parse(int n, String line) throws InvalidClaimException {
        String[] f = line.split(",", 4);
        if (f.length < 2) {
            throw refused(n, "a line needs name,amount,date,note.");
        }
        String name = f[0].trim();
        if (name.isEmpty()) {
            throw refused(n, "a claim needs the name of a person on the sheet.");
        }
        BigDecimal amount;
        try {
            amount = ClaimAmount.parseSigned(f[1]);
            ClaimAmount.corrects(null, amount);
        } catch (InvalidClaimException e) {
            throw refused(n, e.getMessage());
        }
        String dateText = f.length > 2 ? f[2].trim() : "";
        LocalDate date = null;
        if (!dateText.isEmpty()) {
            try {
                date = LocalDate.parse(dateText, ISO);
            } catch (DateTimeParseException e) {
                throw refused(n, "The date must be a date (yyyy-mm-dd).");
            }
        }
        String note = f.length > 3 ? f[3].trim() : "";
        if (note.length() > NOTE_MAX) {
            throw refused(n, "The note is too long.");
        }
        String ref = null;
        int hash = note.lastIndexOf(" #");
        if (hash >= 0) {
            try {
                ref = ClaimRefs.ref(note.substring(hash + 2));
            } catch (InvalidClaimException e) {
                throw refused(n, e.getMessage());
            }
            if (ref != null) {
                note = note.substring(0, hash).trim();
            }
        }
        return new PasteLine(n, name, amount, date, note, ref);
    }

    static InvalidClaimException refused(int line, String message) {
        return new InvalidClaimException("Line " + line + ": " + message);
    }
}
