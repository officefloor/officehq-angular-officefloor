package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks every line of a paste before anything is written, by exactly the claim form's rules: the
 * named person on the sheet (matched as names are compared), the amount, the date (blank for the
 * sheet's today) and the note, refused inside a closed period or after the person's retirement.
 * A line is name,amount,date,note; the note may hold commas and may be absent. Blank lines are skipped.
 */
public class ValidatePaste {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PasteRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            PersonRepository people, ClaimRepository claims, PeriodRepository periods,
            Out<ValidPaste> body) throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String user = request == null ? null : request.user();
        String text = request == null || request.text() == null ? "" : request.text();
        List<ValidPaste.Line> lines = new ArrayList<>();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) continue;
            String at = "Line " + (i + 1) + ": ";
            String[] f = raw[i].split(",", 4);
            String name = f[0].strip();
            String amount = f.length > 1 ? f[1] : "";
            String date = f.length > 2 ? f[2] : "";
            String note = f.length > 3 ? f[3] : "";
            ValidClaim claim;
            try {
                claim = ValidateClaim.check(sheetId, new ClaimRequest(user, amount, date, note, ""), claims);
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException(at + e.getMessage());
            }
            if (name.isEmpty()) {
                throw new InvalidClaimException(at + "Enter a name.");
            }
            var person = people.findByName(claim.sheetId(), name).orElse(null);
            if (person == null) {
                throw new InvalidClaimException(at + name + " is not on this sheet.");
            }
            var day = claim.date() != null ? claim.date() : claims.entryDate(claim.sheetId());
            try {
                ClosedPeriods.refuse(periods, claim.sheetId(), claims.dueByOf(claim.sheetId(), person.id(), day));
                RetiredPeople.refuse(claims, claim.sheetId(), person.id(), day);
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException(at + e.getMessage());
            }
            lines.add(new ValidPaste.Line(person, claim, day));
        }
        if (lines.isEmpty()) {
            throw new InvalidClaimException("Paste at least one line of name,amount,date,note.");
        }
        body.set(new ValidPaste(List.copyOf(lines)));
    }
}
