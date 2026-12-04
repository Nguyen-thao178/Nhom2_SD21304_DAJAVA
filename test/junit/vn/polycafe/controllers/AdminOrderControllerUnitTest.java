package vn.polycafe.controllers;

import java.util.*;
import java.time.Duration;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.polycafe.services.AdminOrderService;
import vn.polycafe.common.*;
import vn.polycafe.api.WorkflowRequests.Command;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính
 * thành testcase độc lập.
 */
class AdminOrderControllerUnitTest {
    AdminOrderService service;
    AdminOrderController controller;

    // Chuẩn bị mock dùng chung; không phải testcase độc lập.
    @BeforeEach
    void setup() {
        service = mock(AdminOrderService.class);
        controller = new AdminOrderController(service);
    }

    // TC21: truyền nguyên page/size tới service; timeout 2 giây cho lời gọi mock.
    @ParameterizedTest
    @CsvSource({ "0,1", "0,10", "1,10", "10000,100" })
    @Timeout(2)
    void passesPagination(int page, int size) {
        var expected = PageResponse.<Map<String, Object>>of(List.of(), page, size, 0);
        when(service.list(null, "", "", null, null, page, size, null)).thenReturn(expected);
        assertSame(expected, controller.list(null, "", "", null, null, page, size, null));
        verify(service).list(null, "", "", null, null, page, size, null);
    }

    // TC22: trả đúng object chi tiết do service cung cấp.
    @Test
    void detailReturnsServiceResult() {
        var id = UUID.randomUUID();
        var data = Map.<String, Object>of("invoice", Map.of("id", id));
        when(service.detail(id, null)).thenReturn(data);
        assertSame(data, controller.detail(id, null));
    }

    // TC23: chuyển đúng mã đơn và Command tới service; không kiểm tra SQL hoặc
    // trạng thái hủy thật.
    @Test
    void cancelPassesReasonAndId() {
        var id = UUID.randomUUID();
        var body = new Command(UUID.randomUUID(), "Customer canceled");
        var result = Map.<String, Object>of("status", "cancelled");
        when(service.cancel(id, body, null)).thenReturn(result);
        assertSame(result, controller.cancel(id, body, null));
    }

    // TC08: giữ nguyên ngoại lệ 409 của service bằng assertThrows().
    @Test
    void preservesBusinessException() {
        var id = UUID.randomUUID();
        var body = new Command(UUID.randomUUID(), "test");
        var failure = new ApiException(409, "Already paid");
        when(service.cancel(id, body, null)).thenThrow(failure);
        assertSame(failure, assertThrows(ApiException.class, () -> controller.cancel(id, body, null)));
    }

    // TC24: lời gọi controller với mock hoàn tất trong 1 giây; không phải SLA
    // production.
    @Test
    void detailDoesNotBlock() {
        assertTimeout(Duration.ofSeconds(1), () -> controller.detail(UUID.randomUUID(), null));
    }
}
