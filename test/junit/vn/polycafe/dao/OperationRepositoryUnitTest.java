package vn.polycafe.dao;
import java.util.*;import java.math.*;import com.fasterxml.jackson.databind.ObjectMapper;import org.springframework.jdbc.core.JdbcTemplate;import org.junit.jupiter.api.*;
import vn.polycafe.common.ApiException;import static org.junit.jupiter.api.Assertions.*;import static org.mockito.Mockito.*;
/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
class OperationRepositoryUnitTest {
 // TC26: bind đúng status và UUID, trả số dòng JDBC đã cập nhật; JDBC là mock.
 @Test void bindsWriteArguments(){var jdbc=mock(JdbcTemplate.class);var db=new OperationRepository(jdbc,new ObjectMapper());String sql="UPDATE invoice SET status=? WHERE id=?";UUID id=UUID.randomUUID();when(jdbc.update(sql,"cancelled",id)).thenReturn(1);assertEquals(1,db.write(sql,"cancelled",id));verify(jdbc).update(sql,"cancelled",id);}
 // TC11: tên bảng không trong allowlist bị chặn trước khi gọi JDBC.
 @Test void refusesUntrustedTable(){var jdbc=mock(JdbcTemplate.class);var db=new OperationRepository(jdbc,new ObjectMapper());assertThrows(IllegalArgumentException.class,()->db.lock("invoice; DROP TABLE invoice",UUID.randomUUID()));verifyNoInteractions(jdbc);}
 // TC12: không có bản ghi thì ném ApiException 404.
 @Test void missingRowIs404(){var db=spy(new OperationRepository(mock(JdbcTemplate.class),new ObjectMapper()));doReturn(List.of()).when(db).rows("SELECT id FROM invoice");assertEquals(404,assertThrows(ApiException.class,()->db.one("SELECT id FROM invoice")).status);}
 // TC13: giữ chính xác 9007199254740993; null chuyển thành BigDecimal.ZERO.
 @Test void moneyPreservesPrecision(){assertEquals(new BigDecimal("9007199254740993"),OperationRepository.money("9007199254740993"));assertEquals(BigDecimal.ZERO,OperationRepository.money(null));}
}
