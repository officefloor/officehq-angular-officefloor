package net.officefloor.hq.app.setting;

import java.util.List;

/** A sheet's settings: its clerk limit (null for no limit) and the roles set on it. */
public record SettingsResponse(String clerkLimit, List<RoleResponse> roles) {
    static SettingsResponse of(String sheetId, SettingRepository repository) {
        return new SettingsResponse(repository.setting(sheetId, SettingRepository.CLERK_LIMIT),
                repository.roles(sheetId));
    }
}
