package net.officefloor.hq.app.sheet;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with the sheet's descendants: its children (the sheets naming it as their parent), their
 * children, and so on, nearest first; each sheet once, the sheet itself never.
 */
public class ListDescendants {
    public void list(@PathVariable("sheetId") String sheetId, JdbcTemplate jdbc, SheetRepository sheets,
            ObjectResponse<List<SheetResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        List<SheetResponse> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        seen.add(id);
        Deque<String> queue = new ArrayDeque<>();
        queue.add(id);
        while (!queue.isEmpty()) {
            String at = queue.poll();
            List<String> children = jdbc.queryForList(
                    "SELECT s.sheet_id FROM sheet_setting s JOIN sheet h ON h.id = s.sheet_id"
                            + " WHERE s.setting_key = ? AND s.setting_value = ? ORDER BY s.sheet_id",
                    String.class, SettingRepository.PARENT, at);
            for (String child : children) {
                if (!seen.add(child)) continue;
                out.add(SheetResponse.of(child, sheets));
                queue.add(child);
            }
        }
        response.send(out);
    }
}
