package quanlythuvien.dao;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Supplies JDBC connections to a DAO while keeping the DAO testable: fakes can
 * hand out a stub connection, production code reads from the Hikari pool.
 */
@FunctionalInterface
public interface ConnectionProvider {

    /**
     * Borrows a connection.
     *
     * @return open connection owned by the caller
     * @throws SQLException when the pool cannot provide one
     */
    Connection getConnection() throws SQLException;
}
