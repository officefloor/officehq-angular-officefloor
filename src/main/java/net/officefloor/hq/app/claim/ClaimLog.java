package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;

/**
 * Writes a line to a claim's status log for the status it has now: by the user, on the sheet's today,
 * with the claim's due as the screen computes it at that moment (null: n/a).
 */
public final class ClaimLog {
    private ClaimLog() {
    }

    public static void write(String sheetId, long claimId, String user, ClaimRepository claims, PersonRepository people,
            RateRepository rates, SettingsRepository settings, SheetRepository sheets) {
        Claim claim = claims.find(sheetId, claimId).orElseThrow();
        Person person = people.find(sheetId, claim.personId()).orElseThrow();
        LocalDate today = sheets.find(sheetId).orElseThrow().today();
        Dues.Late late = settings.late(sheetId, today);
        claims.log(claimId, claim.status(), user, today,
                Dues.due(claim, rates.findOn(sheetId, person.gradeOn(claim.date()), claim.date(), claim.id()).orElse(null),
                        settings.floor(sheetId), late));
    }
}
