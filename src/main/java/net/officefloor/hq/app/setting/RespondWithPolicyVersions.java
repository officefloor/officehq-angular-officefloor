package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with the sheet's policy versions, oldest first, each with the count of claims whose policy version it
 * is (a claim's policy version: the number of versions in force on its date), and the due of those of them that
 * count (OPEN, PENDING and SETTLED), as shown now, added up.
 */
public class RespondWithPolicyVersions {
    public void respond(@PathVariable("sheetId") String sheetId, SettingsRepository repository,
            ClaimRepository claimRepository, Rollup rollup, ObjectResponse<List<PolicyVersionResponse>> response) {
        String sheet = sheetId.trim();
        List<SettingsRepository.PolicyVersion> versions = repository.policyVersionList(sheet);
        List<String> froms = versions.stream().map(SettingsRepository.PolicyVersion::from).toList();
        int[] counts = new int[versions.size() + 1];
        for (LocalDate date : repository.claimDates(sheet)) {
            counts[SettingsRepository.policyVersionOn(froms, date)]++;
        }
        long[] dues = new long[versions.size() + 1];
        Map<Long, Long> dueByClaim = rollup.countingDueByClaim(sheet);
        for (Claim c : claimRepository.list(sheet)) {
            Long due = dueByClaim.get(c.id());
            if (due != null) dues[SettingsRepository.policyVersionOn(froms, c.date())] += due;
        }
        response.send(versions.stream()
                .map(v -> new PolicyVersionResponse(v.version(), v.from().isEmpty() ? "start" : v.from(), v.key(),
                        v.value(), counts[v.version()], Claim.money(dues[v.version()])))
                .toList());
    }
}
