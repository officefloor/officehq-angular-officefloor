package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The sheet's policy versions, oldest first, one line each: the version, its from-date (or "start" for none), the
 * key=value it set, and how many of the sheet's claims have it as their policy version.
 */
public class ListPolicyVersions {
    public void list(@PathVariable("sheetId") String sheetId, SettingsRepository repository,
            ObjectResponse<List<String>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        List<SettingsRepository.PolicyVersion> versions = repository.policyVersionList(id);
        List<LocalDate> froms = versions.stream().map(SettingsRepository.PolicyVersion::from).toList();
        int[] counts = new int[versions.size() + 1];
        for (LocalDate date : repository.claimDates(id)) {
            counts[SettingsRepository.policyVersionOn(froms, date)]++;
        }
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < versions.size(); i++) {
            SettingsRepository.PolicyVersion v = versions.get(i);
            lines.add(v.version() + " " + (v.from() == null ? "start" : v.from().toString()) + " " + v.key() + "="
                    + v.value() + " " + counts[i + 1]);
        }
        response.send(lines);
    }
}
