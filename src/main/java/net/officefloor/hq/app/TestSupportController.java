package net.officefloor.hq.app;

import java.util.Map;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rate.RateStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Per-spec data setup for the end-to-end tests. Profile-guarded so it exists ONLY under the test
 * launch (bin/start sets spring.profiles.active=e2e) — never in a real deploy. Tests call these to
 * ARRANGE data; they ASSERT only through the UI.
 */
@Profile("e2e")
@RestController
@RequestMapping("/__test__")
public class TestSupportController {

    private final Audit audit;
    private final SheetStore sheets;
    private final PersonStore people;
    private final ClaimStore claims;
    private final RateStore rates;
    private final PeriodStore periods;
    private final SettingsStore settings;
    private final net.officefloor.hq.app.person.WatchStore watches;
    private final net.officefloor.hq.app.claim.ClaimLockStore locks;
    private final net.officefloor.hq.app.locale.LocaleStore locales;
    private final net.officefloor.hq.app.columns.ColumnStore columns;

    public TestSupportController(Audit audit, SheetStore sheets, PersonStore people, ClaimStore claims,
            RateStore rates, PeriodStore periods, SettingsStore settings,
            net.officefloor.hq.app.person.WatchStore watches, net.officefloor.hq.app.claim.ClaimLockStore locks,
            net.officefloor.hq.app.locale.LocaleStore locales,
            net.officefloor.hq.app.columns.ColumnStore columns) {
        this.columns = columns;
        this.locks = locks;
        this.locales = locales;
        this.watches = watches;
        this.settings = settings;
        this.audit = audit;
        this.sheets = sheets;
        this.people = people;
        this.claims = claims;
        this.rates = rates;
        this.periods = periods;
    }

    /** Truncate all domain tables and clear the audit file so each spec starts clean. */
    @PostMapping("/reset")
    public void reset() {
        audit.clear();
        locks.clear();
        locales.clear();
        columns.clear();
        claims.clear();
        periods.clear();
        rates.clear();
        settings.clear();
        watches.clear();
        people.clear();
        sheets.clear();
    }

    /**
     * Insert the fixture a spec needs; the payload shape evolves with the schema. Store every field
     * given, or refuse with HTTP 400 naming it — never ignore one silently (AGENTS.md §4.2).
     */
    @PostMapping("/seed")
    public void seed(@RequestBody Map<String, Object> fixture) {
        // TODO: insert rows for the fixture.
    }

    /**
     * Read back what is stored, in the same shape and with the same field names the fixtures use,
     * so the app's test data sets can be checked (AGENTS.md §4.3, §4.4).
     */
    @GetMapping("/fixture")
    public Map<String, Object> fixture() {
        // TODO: return each collection that exists, e.g. {"clients": [...], "invoices": [...]}.
        return Map.of();
    }
}
