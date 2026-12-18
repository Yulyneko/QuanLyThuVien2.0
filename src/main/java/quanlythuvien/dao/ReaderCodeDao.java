package quanlythuvien.dao;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Persistent 8-character reader code shown at the service desk.
 * <p>
 * The code belongs to one reader account and may be replaced once per
 * calendar day ({@code changed_on}), unlike the short-lived single-use QR
 * tokens in {@code qr_token}.
 * </p>
 */
public interface ReaderCodeDao {

    /**
     * Reads the current code of a reader.
     *
     * @param personId reader primary key
     * @return code, or empty when the reader has none yet
     */
    Optional<String> codeOf(String personId);

    /**
     * Resolves a code to its owner.
     *
     * @param code normalized 8-character code
     * @return reader primary key, or empty when the code is unknown
     */
    Optional<String> personOf(String code);

    /**
     * Calendar day of the last code change.
     *
     * @param personId reader primary key
     * @return last change date, or empty when never changed
     */
    Optional<LocalDate> changedOn(String personId);

    /**
     * Stores a first code for a reader.
     *
     * @param personId reader primary key
     * @param code      new code
     * @return true when inserted; false when the reader already has one or the
     *         code is taken
     */
    boolean insert(String personId, String code);

    /**
     * Replaces the code if it was not changed yet today.
     *
     * @param personId  reader primary key
     * @param code      replacement code
     * @param changedOn today's date
     * @return true when updated; false when refused today or the code is taken
     */
    boolean updateCode(String personId, String code, LocalDate changedOn);
}
