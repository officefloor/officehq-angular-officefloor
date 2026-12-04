package net.officefloor.hq.app.setting;

import java.util.List;

/**
 * The sheet's settings as the screen shows them: the clerk limit ("" no limit), the roles assigned and the
 * floor (two decimals).
 */
public record SettingsResponse(String clerkLimit, List<RoleResponse> roles, String floor) {
    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        return new SettingsResponse(SettingsRepository.money(repository.clerkLimit(sheetId)),
                repository.roles(sheetId), SettingsRepository.money(repository.floor(sheetId)));
    }
}
