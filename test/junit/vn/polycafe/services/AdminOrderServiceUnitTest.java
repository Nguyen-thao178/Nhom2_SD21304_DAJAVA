package vn.polycafe.services;
import java.util.*;import java.math.BigDecimal;
import org.junit.jupiter.api.*;import org.junit.jupiter.params.ParameterizedTest;import org.junit.jupiter.params.provider.*;
import vn.polycafe.dao.OperationRepository;import vn.polycafe.common.*;import vn.polycafe.api.WorkflowRequests.Command;
import static org.mockito.Mockito.*;import static org.mockito.ArgumentMatchers.*;import static org.junit.jupiter.api.Assertions.*;
/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
class AdminOrderServiceUnitTest {
 OperationRepository db;AccessService access;CommandService commands;AdminOrderService service;
 // Chuẩn bị mock; không có kết nối database thật.
 @BeforeEach void setup(){db=mock(OperationRepository.class);access=mock(AccessService.class);commands=mock(CommandService.class);service=new AdminOrderService(db,access,commands,mock(InventoryService.class),mock(OrderService.class),mock(AuditService.class));}
 // TC03, TC04: page=-1/10001 hoặc size=0/101 phải lỗi 400 trước khi đọc DAO/quyền.
 @ParameterizedTest @CsvSource({"-1,10","10001,10","0,0","0,101"})
 void rejectsPaginationOutsideBounds(int page,int size){var e=assertThrows(ApiException.class,()->service.list(null,"","",null,null,page,size,null));assertEquals(400,e.status);verifyNoInteractions(db,access);}
 // TC07: lý do rỗng hoặc toàn khoảng trắng phải lỗi 400, không đọc/ghi DAO.
 @ParameterizedTest @ValueSource(strings={""," ","   "}) void requiresCancelReason(String reason){assertEquals(400,assertThrows(ApiException.class,()->service.cancel(UUID.randomUUID(),new Command(UUID.randomUUID(),reason),null)).status);verifyNoInteractions(db);}
 // TC05: có quyền và DB mock rỗng thì trả items rỗng, totalElements=0.
 @Test void returnsEmptyPageWithValidScope(){var branch=UUID.randomUUID();when(access.require(null,branch,"order.read")).thenReturn(BigDecimal.ZERO);when(db.one(anyString(),any(Object[].class))).thenReturn(Map.of("total",0L));when(db.rows(anyString(),any(Object[].class))).thenReturn(List.of());var result=service.list(branch,"","",null,null,0,10,null);assertEquals(0,result.totalElements());assertTrue(result.items().isEmpty());}
 // TC06: không có quyền đọc thì lỗi 403 và không truy vấn DAO.
 @Test void deniesReadBeforeQuery(){var branch=UUID.randomUUID();doThrow(new ApiException(403,"Forbidden")).when(access).require(null,branch,"order.read");assertEquals(403,assertThrows(ApiException.class,()->service.list(branch,"","",null,null,0,10,null)).status);verifyNoInteractions(db);}
}
