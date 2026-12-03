package net.officefloor.hq.app.settings;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Dues;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * A sheet's policy versions with their claim counts and the due of their claims that count, added up
 * (GET /api/sheets/{sheetId}/policy-versions).
 */
public class LoadPolicyVersions {
    public void load(@PathVariable("sheetId") String sheetId, SettingsRepository settings, ClaimRepository claims,
            PersonRepository people, RateRepository rates, SheetRepository sheets, Out<PolicyVersionsResponse> out) {
        String id = sheetId.trim();
        List<PolicyVersionResponse> versions = settings.policyVersionLines(id);
        BigDecimal[] totals = new BigDecimal[versions.size() + 1];
        if (!versions.isEmpty()) {
            Dues dues = new Dues(rates.effective(id), settings.floors(id),
                    settings.late(id, sheets.today(id).orElse(null)), claims.numberDates(id));
            Map<Long, PersonResponse> byId = new HashMap<>();
            for (PersonResponse p : people.list(id)) {
                byId.put(p.id(), p);
            }
            for (ClaimResponse c : claims.list(id)) {
                if (!Dues.counts(c)) {
                    continue;
                }
                int under = 0;
                for (PolicyVersionResponse v : versions) {
                    if (v.from() == null || (c.date() != null && v.from().compareTo(c.date()) <= 0)) {
                        under++;
                    }
                }
                if (under == 0) {
                    continue;
                }
                PersonResponse p = byId.get(c.personId());
                if (p == null) {
                    continue;
                }
                BigDecimal d = dues.due(c, p.grades());
                if (d != null) {
                    totals[under] = totals[under] == null ? d : totals[under].add(d);
                }
            }
        }
        List<PolicyVersionResponse> lines = new ArrayList<>();
        for (PolicyVersionResponse v : versions) {
            BigDecimal t = v.version() < totals.length && totals[v.version()] != null ? totals[v.version()]
                    : BigDecimal.ZERO;
            lines.add(new PolicyVersionResponse(v.version(), v.from(), v.key(), v.value(), v.claims(),
                    t.setScale(2, java.math.RoundingMode.HALF_EVEN).toPlainString()));
        }
        out.set(new PolicyVersionsResponse(lines));
    }
}
