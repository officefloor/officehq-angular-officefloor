package net.officefloor.hq.app.setting;

import java.util.List;

/** A sheet's settings: its clerk limit (null for no limit), its floor (two decimals) and the roles set on it. */
public record SettingsResponse(String clerkLimit, String floor, List<RoleResponse> roles) {
    static SettingsResponse of(String sheetId, SettingRepository repository) {
        return new SettingsResponse(repository.setting(sheetId, SettingRepository.CLERK_LIMIT),
                repository.floor(sheetId).toPlainString(), repository.roles(sheetId));
    }
}
