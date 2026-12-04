package vn.polycafe.report;
import java.time.*;import java.util.*;import org.junit.jupiter.api.*;import org.junit.jupiter.params.ParameterizedTest;import org.junit.jupiter.params.provider.ValueSource;
import vn.polycafe.services.RevenueService;import vn.polycafe.common.ApiException;
import static org.mockito.Mockito.*;import static org.junit.jupiter.api.Assertions.*;
/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
class ReportControllerUnitTest {
 // TC27: limit=1/5/20 được chuyển nguyên tới service, trả đúng kết quả; timeout 2 giây.
 @ParameterizedTest @ValueSource(ints={1,5,20}) @Timeout(2)
 void forwardsTopLimit(int limit){var service=mock(RevenueService.class);var controller=new ReportController(service);var from=LocalDate.of(2026,12,1);var to=from.plusDays(1);var data=Map.<String,Object>of("items",List.of());when(service.topDrinks(from,to,null,limit,"drink",null)).thenReturn(data);assertSame(data,controller.topDrinks(from,to,null,limit,"drink",null));}
 // TC28: controller giữ nguyên lỗi 403 do service báo; không xác minh SecurityFilter.
 @Test void propagatesForbidden(){var service=mock(RevenueService.class);var controller=new ReportController(service);when(service.report(null,null,null,null)).thenThrow(new ApiException(403,"Forbidden"));assertEquals(403,assertThrows(ApiException.class,()->controller.report(null,null,null,null)).status);}
}
