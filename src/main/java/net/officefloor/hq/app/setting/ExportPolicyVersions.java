package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The sheet's policy versions for the CSV export, oldest first: each version with how many of the sheet's claims have
 * it as their policy version, and the dues of those of them that count, added up.
 */
public class ExportPolicyVersions {
    public void export(@PathVariable("sheetId") String sheetId, SettingsRepository repository, Rollup rollup,
            ObjectResponse<List<PolicyExportLine>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        List<SettingsRepository.PolicyVersion> versions = repository.policyVersionList(id);
        List<LocalDate> froms = versions.stream().map(SettingsRepository.PolicyVersion::from).toList();
        int[] counts = new int[versions.size() + 1];
        BigDecimal[] dues = new BigDecimal[versions.size() + 1];
        java.util.Arrays.fill(dues, BigDecimal.ZERO.setScale(2));
        for (Rollup.ClaimDue c : rollup.claimDues(id)) {
            int v = SettingsRepository.policyVersionOn(froms, c.date());
            counts[v]++;
            if (c.due() != null) {
                dues[v] = dues[v].add(c.due());
            }
        }
        List<PolicyExportLine> lines = new ArrayList<>();
        for (int i = 0; i < versions.size(); i++) {
            SettingsRepository.PolicyVersion v = versions.get(i);
            lines.add(new PolicyExportLine(v.version(), v.from() == null ? "" : v.from().toString(), v.key(),
                    v.value(), counts[i + 1], dues[i + 1].setScale(2).toPlainString()));
        }
        response.send(lines);
    }

    /** One version's line of the export. */
    public record PolicyExportLine(int version, String from, String key, String value, int claims, String dueTotal) {
    }
}
