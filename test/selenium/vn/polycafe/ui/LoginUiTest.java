package vn.polycafe.ui;
import org.testng.annotations.*;import org.testng.*;
/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
public class LoginUiTest extends BaseUiTest {
 // Dữ liệu TC14: lấy TEST_USERNAME/TEST_PASSWORD; ví dụ manual admin1 / 123 trong test plan.
 @DataProvider(name="staffAccounts") public Object[][] staffAccounts(){String user=System.getenv("TEST_USERNAME"),pass=System.getenv("TEST_PASSWORD");return new Object[][]{{user,pass}};}
 // TC14: đăng nhập tài khoản nhân viên/quản trị và kiểm tra chuyển tới /app/. Không dùng cho tài khoản khách hàng.
 @Test(groups={"ui","smoke"},dataProvider="staffAccounts") public void staffCanLogin(String username,String password){var page=new LoginPage(driver()).open();page.login(username,password);Assert.assertTrue(page.staffHomeVisible());}
}
