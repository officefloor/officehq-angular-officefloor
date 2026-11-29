package net.officefloor.hq.app.setting;

import java.util.List;

/** A sheet's settings: its clerk limit (null for no limit), its floor (two decimals), its terms (days) and the roles set on it. */
public record SettingsResponse(String clerkLimit, String floor, int terms, List<RoleResponse> roles) {
    static SettingsResponse of(String sheetId, SettingRepository repository) {
        return new SettingsResponse(repository.setting(sheetId, SettingRepository.CLERK_LIMIT),
                repository.floor(sheetId).toPlainString(), repository.terms(sheetId), repository.roles(sheetId));
    }
}
