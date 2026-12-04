package vn.polycafe.qa;
import java.util.*;import org.testng.annotations.*;import org.testng.Assert;import vn.polycafe.common.PageResponse;
/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
public class PaginationDataTest {
 // Nguồn dữ liệu TC30; DataProvider không phải một testcase chạy độc lập.
 @DataProvider(name="pages") public Object[][] pages(){return new Object[][]{{0L,10,0},{10L,10,1},{11L,10,2},{86L,10,9}};}
 // TC29: giữ nguyên danh sách items có một hóa đơn mẫu; điều kiện trước của TC30.
 @Test(groups="smoke") public void fixtureReady(){Assert.assertEquals(PageResponse.of(List.of("HD001"),0,10,1).items(),List.of("HD001"));}
 // TC30: DataProvider chạy total=0/10/11/86; chỉ chạy khi TC29 đạt.
 @Test(groups={"regression","data-driven"},dataProvider="pages",dependsOnMethods="fixtureReady") public void pageCounts(long total,int size,int pages){Assert.assertEquals(PageResponse.of(List.of(),0,size,total).totalPages(),pages);}
}
