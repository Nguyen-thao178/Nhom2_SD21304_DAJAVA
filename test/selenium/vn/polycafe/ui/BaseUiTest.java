package vn.polycafe.ui;
import org.openqa.selenium.WebDriver;import org.openqa.selenium.chrome.*;import org.openqa.selenium.edge.*;import java.nio.file.*;import org.testng.annotations.*;import org.testng.SkipException;
/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
public class BaseUiTest {
 private WebDriver driver;
 public WebDriver driver(){return driver;}
 // Hỗ trợ TC14/TC20: chỉ mở browser khi bật UI và có biến tài khoản; không phải test độc lập.
 @BeforeMethod(alwaysRun=true) public void openBrowser(){if(!Boolean.getBoolean("ui.enabled"))throw new SkipException("UI disabled: backend-only stage. Use -Dui.enabled=true when UI is ready.");if(System.getenv("TEST_USERNAME")==null||System.getenv("TEST_PASSWORD")==null)throw new SkipException("Set TEST_USERNAME and TEST_PASSWORD.");if(System.getProperty("ui.browser",System.getProperty("browser","edge")).equalsIgnoreCase("edge")){Path binary=Path.of("drivers","edge","msedgedriver.exe");if(!Files.exists(binary))binary=Path.of("test","drivers","edge","msedgedriver.exe");if(Files.exists(binary))System.setProperty("webdriver.edge.driver",binary.toAbsolutePath().toString());var options=new EdgeOptions();if(Boolean.parseBoolean(System.getProperty("ui.headless","true")))options.addArguments("--headless=new");options.addArguments("--window-size=1440,1000");driver=new EdgeDriver(options);}else{var options=new ChromeOptions();if(Boolean.parseBoolean(System.getProperty("ui.headless","true")))options.addArguments("--headless=new");options.addArguments("--window-size=1440,1000");driver=new ChromeDriver(options);}}
 // Hỗ trợ TC14/TC20: đóng browser sau mỗi lần test, kể cả thất bại.
 @AfterMethod(alwaysRun=true) public void closeBrowser(){if(driver!=null){driver.quit();driver=null;}}
}
