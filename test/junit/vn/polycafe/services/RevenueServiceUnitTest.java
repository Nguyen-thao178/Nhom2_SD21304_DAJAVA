package vn.polycafe.services;
import java.time.*;import org.junit.jupiter.api.*;import org.junit.jupiter.params.ParameterizedTest;import org.junit.jupiter.params.provider.ValueSource;
import vn.polycafe.dao.OperationRepository;import vn.polycafe.common.ApiException;
import static org.mockito.Mockito.*;import static org.junit.jupiter.api.Assertions.*;
/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
class RevenueServiceUnitTest {
 // TC09: limit ngoài [1,20] phải lỗi 400 và không truy vấn DAO.
 @ParameterizedTest @ValueSource(ints={0,21,-1}) void rejectsTopLimit(int limit){var db=mock(OperationRepository.class);var service=new RevenueService(db,mock(AccessService.class));var from=LocalDate.of(2026,12,1);assertEquals(400,assertThrows(ApiException.class,()->service.topDrinks(from,from.plusDays(1),null,limit,"drink",null)).status);verifyNoInteractions(db);}
 // TC10: khoảng ngày 0/-1/367 ngày không hợp lệ, lỗi 400 trước DAO.
 @ParameterizedTest @ValueSource(ints={0,-1,367}) void rejectsPeriod(int days){var db=mock(OperationRepository.class);var service=new RevenueService(db,mock(AccessService.class));var from=LocalDate.of(2026,12,1);assertEquals(400,assertThrows(ApiException.class,()->service.report(from,from.plusDays(days),null,null)).status);verifyNoInteractions(db);}
}
