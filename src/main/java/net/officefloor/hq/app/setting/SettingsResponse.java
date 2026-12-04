package net.officefloor.hq.app.setting;

import java.util.List;

/** The sheet's settings as the screen shows them: the clerk limit ("" no limit) and the roles assigned. */
public record SettingsResponse(String clerkLimit, List<RoleResponse> roles) {
    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        return new SettingsResponse(SettingsRepository.money(repository.clerkLimit(sheetId)),
                repository.roles(sheetId));
    }
}
