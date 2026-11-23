package net.officefloor.hq.app.setting;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SheetRoleRepository extends JpaRepository<SheetRole, Long>, SheetRoleRepositoryCustom {

    List<SheetRole> findBySheetIdOrderByUserAsc(String sheetId);

    Optional<SheetRole> findBySheetIdAndUser(String sheetId, String user);

    /** The role assigned to the user on the sheet, or clerk when none is (no delegation counted). */
    default String assignedRoleOf(String sheetId, String user) {
        return findBySheetIdAndUser(sheetId, user).map(SheetRole::getRole).orElse(SheetRole.CLERK);
    }
}
