package net.officefloor.hq.app.person;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersonRepository extends JpaRepository<Person, Long> {

    /** A sheet's people in list order: by position (see {@link Person#getPosition}), then as added. */
    List<Person> findBySheetIdOrderByPositionAscIdAsc(String sheetId);

    /** The highest position on the sheet (0 when it has no one). */
    @org.springframework.data.jpa.repository.Query(
            "select coalesce(max(p.position), 0) from Person p where p.sheetId = :sheetId")
    long maxPosition(@org.springframework.data.repository.query.Param("sheetId") String sheetId);

    /** The position for a person new to the sheet: after everyone on it. */
    default long nextPosition(String sheetId) {
        return maxPosition(sheetId) + 1;
    }

    /** The person on the sheet with this name key (see {@link Person#nameKey}), if any. */
    Optional<Person> findBySheetIdAndNameKey(String sheetId, String nameKey);

    /** The people on the sheet with this contact (see {@link Person#contactKey}). */
    List<Person> findBySheetIdAndContact(String sheetId, String contact);

    Optional<Person> findByIdAndSheetId(Long id, String sheetId);

    /** The person on the sheet with this alias key (see {@link Person#nameKey}), if any. */
    @org.springframework.data.jpa.repository.Query(
            "select p from Person p join p.aliases a where p.sheetId = :sheetId and a.aliasKey = :key")
    List<Person> findBySheetIdAndAliasKey(@org.springframework.data.repository.query.Param("sheetId") String sheetId,
            @org.springframework.data.repository.query.Param("key") String key);

    /** The person on the sheet this name names: by their name, else by one of their aliases (both
     *  compared as names are: trimmed, ignoring case). */
    default Optional<Person> findBySheetIdAndNameOrAlias(String sheetId, String name) {
        String key = Person.nameKey(name);
        Optional<Person> found = findBySheetIdAndNameKey(sheetId, key);
        return found.isPresent() ? found : findBySheetIdAndAliasKey(sheetId, key).stream().findFirst();
    }

    /** Whether this name (compared as names are) is a name or an alias of someone on the sheet. */
    default boolean nameOrAliasTaken(String sheetId, String name) {
        return findBySheetIdAndNameOrAlias(sheetId, name).isPresent();
    }
}
