package vn.polycafe.ui;
import java.nio.file.*;import org.testng.*;import org.openqa.selenium.*;
/** Đối chiếu ID: docs/test/TEST_CASES.csv. Chú thích hỗ trợ không được tính thành testcase độc lập. */
public class FailureScreenshotListener implements ITestListener {
 // Hỗ trợ TC20: chụp PNG khi một UI test thất bại và driver còn tồn tại. Đây là listener, không phải test tự gây lỗi để xác minh ảnh.
 @Override public void onTestFailure(ITestResult result){if(!(result.getInstance() instanceof BaseUiTest test)||test.driver()==null)return;try{Path folder=Path.of("target","screenshots");Files.createDirectories(folder);Path output=folder.resolve(result.getMethod().getMethodName()+"-"+System.nanoTime()+".png");Files.write(output,((TakesScreenshot)test.driver()).getScreenshotAs(OutputType.BYTES));Reporter.log("Screenshot: "+output.toAbsolutePath(),true);}catch(Exception e){Reporter.log("Screenshot unavailable: "+e.getClass().getSimpleName(),true);}}
}
