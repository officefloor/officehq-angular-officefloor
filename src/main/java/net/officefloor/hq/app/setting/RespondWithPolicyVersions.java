package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with the sheet's policy versions, oldest first, each with the count of claims whose policy version it
 * is (a claim's policy version: the number of versions in force on its date).
 */
public class RespondWithPolicyVersions {
    public void respond(@PathVariable("sheetId") String sheetId, SettingsRepository repository,
            ObjectResponse<List<PolicyVersionResponse>> response) {
        String sheet = sheetId.trim();
        List<SettingsRepository.PolicyVersion> versions = repository.policyVersionList(sheet);
        List<String> froms = versions.stream().map(SettingsRepository.PolicyVersion::from).toList();
        int[] counts = new int[versions.size() + 1];
        for (LocalDate date : repository.claimDates(sheet)) {
            counts[SettingsRepository.policyVersionOn(froms, date)]++;
        }
        response.send(versions.stream()
                .map(v -> new PolicyVersionResponse(v.version(), v.from().isEmpty() ? "start" : v.from(), v.key(),
                        v.value(), counts[v.version()]))
                .toList());
    }
}
