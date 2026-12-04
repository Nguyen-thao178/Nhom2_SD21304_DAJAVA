package vn.polycafe.common;

import java.util.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
class PageResponseUnitTest {
    @ParameterizedTest
    @CsvSource({ "0,10,0", "1,10,1", "9,10,1", "10,10,1", "11,10,2", "100,10,10" })
    // TC01, TC02: BV - tổng 0/1/9/10/11/100, size=10; kiểm tra số trang và tổng dòng.
 void roundsPages(long total, int size, int expected) {
        var result = PageResponse.of(List.of(), 0, size, total);
        assertEquals(expected, result.totalPages());
        assertEquals(total, result.totalElements());
    }
}
