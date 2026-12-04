package vn.polycafe.ui;
import java.time.Duration;import org.openqa.selenium.*;import org.openqa.selenium.support.ui.*;
/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
public class LoginPage {
 private final WebDriver driver;private final WebDriverWait wait;
 public LoginPage(WebDriver driver){this.driver=driver;wait=new WebDriverWait(driver,Duration.ofSeconds(10));}
 // Hỗ trợ TC14: mở URL /login.
 public LoginPage open(){driver.get(System.getProperty("ui.baseUrl","http://127.0.0.1:5173")+"/login");return this;}
 // Hỗ trợ TC14: nhập tài khoản từ DataProvider rồi bấm đăng nhập; không hard-code mật khẩu.
 public void login(String username,String password){var user=wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("input[autocomplete='username']")));user.sendKeys(username);driver.findElement(By.cssSelector("input[type='password']")).sendKeys(password);driver.findElement(By.cssSelector("button[type='submit']")).click();}
 // Hỗ trợ TC14: chỉ chờ URL có /app/; chưa chứng minh dữ liệu/quyền trên màn hình đúng.
 public boolean staffHomeVisible(){return wait.until(d->d.getCurrentUrl().contains("/app/"));}
}
