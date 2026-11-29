package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The sheet's policy versions for export, oldest first: each with its claim count and the due (as shown
 * now) of its claims that count in the live totals, added up (two decimals).
 */
public class ListPolicyExport {

    /** One exported policy version. */
    public record PolicyExportLine(int version, String from, String key, String value, int claims, String dueTotal) {}

    public void list(@PathVariable("sheetId") String sheetId, SettingRepository settings, ClaimRepository claims,
            Rollup rollup, ObjectResponse<List<PolicyExportLine>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        List<SettingRepository.PolicyVersion> versions = settings.policyVersions(id);
        Map<Long, BigDecimal> dues = rollup.countedDues(id);
        BigDecimal[] totals = new BigDecimal[versions.size() + 1];
        java.util.Arrays.fill(totals, BigDecimal.ZERO);
        for (ClaimResponse c : claims.list(id)) {
            BigDecimal d = dues.get(c.id());
            if (d == null) continue;
            int v = 0;
            for (SettingRepository.PolicyVersion pv : versions) if (pv.from() == null || pv.from().compareTo(c.date()) <= 0) v++;
            totals[v] = totals[v].add(d);
        }
        List<PolicyExportLine> out = new ArrayList<>();
        for (SettingRepository.PolicyVersion pv : versions) {
            BigDecimal t = pv.version() < totals.length ? totals[pv.version()] : BigDecimal.ZERO;
            out.add(new PolicyExportLine(pv.version(), pv.from(), pv.key(), pv.value(), pv.claims(),
                    t.setScale(2, java.math.RoundingMode.HALF_EVEN).toPlainString()));
        }
        response.send(out);
    }
}
