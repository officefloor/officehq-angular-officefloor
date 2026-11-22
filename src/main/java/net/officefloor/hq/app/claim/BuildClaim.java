package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.PersonNotFoundException;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Add the claim to the person; a claim without a date takes the sheet's today. */
public class BuildClaim {
    public void build(@PathVariable("personId") String personId, @Val ClaimChange change,
            PersonRepository people, SheetRepository sheets, ClaimRepository claims, Out<Claim> claimOut)
            throws PersonNotFoundException {
        long id;
        try {
            id = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(personId);
        }
        if (people.find(change.sheetId(), id).isEmpty()) {
            throw new PersonNotFoundException(personId);
        }
        LocalDate date = change.date() != null ? change.date()
                : sheets.find(change.sheetId()).orElseThrow().today();
        claimOut.set(claims.insert(change.sheetId(), id, change.amount(), date, change.note()));
    }
}
