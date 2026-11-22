package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import net.officefloor.hq.app.history.AsOfSheets;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;

/**
 * A claim's due as it stood at the end of a date, worked out as the as-of view does: the sheet as it stood then (every
 * change made while its today was on or before the date), with the date as its today. Run outside any transaction.
 */
public final class ClaimDueAsOf {

    /** The due then (null inside: n/a). */
    public record Due(BigDecimal due) {
    }

    private ClaimDueAsOf() {
    }

    /** The claim's due at the end of {@code date}; empty when the claim did not exist then. */
    public static Optional<Due> of(String sheetId, long claimId, LocalDate date, AsOfSheets asOf, ClaimRepository claims,
            PersonRepository people, RateRepository rates, SettingsRepository settings, SheetRepository sheets) {
        Optional<Due> due = asOf.read(sheetId, date, () -> {
            Claim claim = claims.find(sheetId, claimId).orElse(null);
            if (claim == null) {
                return Optional.<Due>empty();
            }
            Person person = people.find(sheetId, claim.personId()).orElse(null);
            if (person == null) {
                return Optional.<Due>empty();
            }
            LocalDate today = sheets.find(sheetId).orElseThrow().today();
            Dues.Late late = settings.late(sheetId, today);
            return Optional.of(new Due(Dues.due(claim,
                    rates.findOn(sheetId, person.gradeOn(claim.date()), claim.date(), claim.id()).orElse(null),
                    settings.floor(sheetId), late)));
        });
        return due == null ? Optional.empty() : due;
    }
}
