package com.barangayconnect.dao;

import com.barangayconnect.config.AppContext;
import com.barangayconnect.database.ConnectionProvider;
import com.barangayconnect.exception.DataAccessException;
import com.barangayconnect.model.Resident;
import com.barangayconnect.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/** Integration tests for DAO behaviour: code generation, transactions and constraints. */
class DaoIntegrationTest {

    private ConnectionProvider db;
    private ResidentDAO residentDAO;

    @BeforeEach
    void setUp() {
        AppContext context = TestDatabase.freshContext();
        db = context.getConnectionProvider();
        residentDAO = new ResidentDAO(db);
    }

    @Test
    void insertAssignsSequentialResidentCodes() {
        Resident first = TestDatabase.residentDetails("Ana", "Uno");
        Resident second = TestDatabase.residentDetails("Ben", "Dos");
        db.inTransaction(conn -> residentDAO.insert(conn, first));
        db.inTransaction(conn -> residentDAO.insert(conn, second));

        assertEquals("RES-001", first.getResidentCode());
        assertEquals("RES-002", second.getResidentCode());
        assertEquals("Dos", residentDAO.findByCode("RES-002").orElseThrow().getLastName());
    }

    @Test
    void failedTransactionIsRolledBack() {
        Resident resident = TestDatabase.residentDetails("Rolled", "Back");
        assertThrows(DataAccessException.class, () -> db.inTransaction(conn -> {
            residentDAO.insert(conn, resident);
            throw new SQLException("Simulated failure after the insert");
        }));
        assertTrue(residentDAO.findAll().isEmpty(), "The insert must have been undone");
    }

    @Test
    void uniquePersonConstraintIsEnforcedByDatabase() {
        db.inTransaction(conn -> residentDAO.insert(conn, TestDatabase.residentDetails("Same", "Person")));
        assertTrue(residentDAO.personExists("Same", "Person", TestDatabase.residentDetails("x", "y").getBirthDate(), 0));
        assertThrows(DataAccessException.class, () -> db.inTransaction(
                conn -> residentDAO.insert(conn, TestDatabase.residentDetails("Same", "Person"))));
    }

    @Test
    void searchMatchesPartialNamesAndCodes() {
        db.inTransaction(conn -> residentDAO.insert(conn, TestDatabase.residentDetails("Ligaya", "Mercado")));
        assertEquals(1, residentDAO.search("merc").size());
        assertEquals(1, residentDAO.search("Ligaya Merc").size());
        assertEquals(1, residentDAO.search("RES-00").size());
        assertEquals(0, residentDAO.search("zzz").size());
    }

    @Test
    void searchTextIsNotExecutedAsSql() {
        db.inTransaction(conn -> residentDAO.insert(conn, TestDatabase.residentDetails("Safe", "Record")));
        // A classic injection attempt is treated as plain search text by the prepared statement.
        assertEquals(0, residentDAO.search("' OR '1'='1").size());
        assertEquals(1, residentDAO.findAll().size());
    }
}
