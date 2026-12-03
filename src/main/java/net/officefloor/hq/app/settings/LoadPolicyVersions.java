package net.officefloor.hq.app.settings;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** A sheet's policy versions with their claim counts (GET /api/sheets/{sheetId}/policy-versions). */
public class LoadPolicyVersions {
    public void load(@PathVariable("sheetId") String sheetId, SettingsRepository settings,
            Out<PolicyVersionsResponse> out) {
        out.set(new PolicyVersionsResponse(settings.policyVersionLines(sheetId.trim())));
    }
}
