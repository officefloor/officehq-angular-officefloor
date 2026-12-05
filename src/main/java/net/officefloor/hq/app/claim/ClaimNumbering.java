package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/** Numbers a claim on its sheet the way opening it does (see {@link OpenClaim#number}). */
@Service
public class ClaimNumbering {
    private final ClaimRepository claims;
    private final SheetRepository sheets;
    private final SettingsRepository settings;
    private final PeriodRepository periods;

    public ClaimNumbering(ClaimRepository claims, SheetRepository sheets, SettingsRepository settings,
            PeriodRepository periods) {
        this.claims = claims;
        this.sheets = sheets;
        this.settings = settings;
        this.periods = periods;
    }

    /** Gives the claim its sheet's next number; gives back the number it took. */
    public String next(Claim claim) {
        return OpenClaim.number(claim, claims, sheets, settings, periods);
    }
}
