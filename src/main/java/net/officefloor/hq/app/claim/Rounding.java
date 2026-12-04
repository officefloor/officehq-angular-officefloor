package net.officefloor.hq.app.claim;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * How a claim's live figures round to cents: a claim dated before the sheet's policy date (blank:
 * the sheet's today) rounds half up; on or after it, half to even. A correction rounds by the date
 * of the settled claim it corrects, not its own. A rounding mode in force on that date (a dated setting)
 * overrides the policy date.
 */
public final class Rounding {
    private Rounding() {
    }

    /** The rounding for a claim rounding by the date, under the policy date in force. */
    public static RoundingMode of(String roundDate, LocalDate policyDate) {
        return LocalDate.parse(roundDate).isBefore(policyDate) ? RoundingMode.HALF_UP : RoundingMode.HALF_EVEN;
    }

    /**
     * The rounding for a claim rounding by the date: the rounding mode in force on that date (half-up or
     * half-even), else as the policy date decides.
     */
    public static RoundingMode of(String roundDate, LocalDate policyDate,
            net.officefloor.hq.app.settings.SettingsStore.History modes) {
        String mode = modes == null ? null : modes.on(LocalDate.parse(roundDate));
        if ("half-up".equals(mode)) {
            return RoundingMode.HALF_UP;
        }
        if ("half-even".equals(mode)) {
            return RoundingMode.HALF_EVEN;
        }
        return of(roundDate, policyDate);
    }

    /** The date a claim rounds by: a correction's is that of the settled claim it corrects (among the claims given). */
    public static String dateOf(Claim claim, List<Claim> claims) {
        if (claim.correction() && claim.corrects() != null) {
            for (Claim c : claims) {
                if (c.personId() == claim.personId() && claim.corrects().equals(c.number())
                        && ClaimStatus.SETTLED.equals(c.status())) {
                    return c.date();
                }
            }
        }
        return claim.date();
    }
}
