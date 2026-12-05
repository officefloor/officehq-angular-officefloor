package net.officefloor.hq.app.pool;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import org.springframework.stereotype.Service;

/** Takes the sheet's pools as they stand now, to fix the cuts of a period being closed. */
@Service
public class PoolFreeze {

    private final PoolRepository pools;
    private final PersonRepository people;
    private final SettingsRepository settings;
    private final SheetRepository sheets;

    public PoolFreeze(PoolRepository pools, PersonRepository people, SettingsRepository settings,
            SheetRepository sheets) {
        this.pools = pools;
        this.people = people;
        this.settings = settings;
        this.sheets = sheets;
    }

    /** The sheet's pools, pot, retired and held people as they stand now, at the sheet's today. */
    public FrozenPools now(String sheetId) {
        LocalDate day = sheets.today(sheetId);
        List<String> retired = new ArrayList<>();
        List<String> held = new ArrayList<>();
        for (Person p : people.list(sheetId)) {
            if (p.retired()) retired.add(String.valueOf(p.id()));
            if (day != null && p.holds() != null && p.holds().stream().anyMatch(h -> h.covers(day))) {
                held.add(String.valueOf(p.id()));
            }
        }
        Long pot = settings.pot(sheetId);
        return new FrozenPools(day == null ? "" : day.toString(), pot == null ? "" : money(pot),
                new ArrayList<>(pools.list(sheetId)), retired, held);
    }

    static String money(long cents) {
        String sign = cents < 0 ? "-" : "";
        long a = Math.abs(cents);
        return sign + (a / 100) + "." + String.format("%02d", a % 100);
    }
}
