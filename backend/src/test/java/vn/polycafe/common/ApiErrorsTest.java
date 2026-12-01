package vn.polycafe.common;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.dao.DataAccessResourceFailureException;
import static org.junit.jupiter.api.Assertions.*;

class ApiErrorsTest {
    @Test void queryFailureIsNotReportedAsConnectionFailure() {
        var advice = new ApiErrors();
        var response = advice.query(new BadSqlGrammarException("report", "SELECT broken", new SQLException("syntax", "42601")));
        assertEquals(500, response.getStatusCode().value());
        assertFalse(response.getBody().toString().contains("SELECT broken"));
        assertFalse(response.getBody().toString().contains("Kiểm tra kết nối"));
    }
    @Test void connectionFailureRemainsUnavailable() {
        assertEquals(503, new ApiErrors().database(new DataAccessResourceFailureException("offline")).getStatusCode().value());
    }
}
