JUnit: mvn -f backend/pom.xml -Dtest=*UnitTest test
TestNG: mvn -f test/pom.xml test
Default suite does not run browser. UI requires -Dui.enabled=true plus TEST_USERNAME/TEST_PASSWORD. See docs/test/TEST_PLAN.txt.

Edge is the default UI browser. Driver: test/drivers/edge/msedgedriver.exe (ignored by Git). Use -Dbrowser=chrome to switch.

From repository root: mvn -Pui-tests test '-Dui.browser=edge' '-Dui.headless=false'. Set TEST_USERNAME and TEST_PASSWORD first. Without credentials UI is skipped.
