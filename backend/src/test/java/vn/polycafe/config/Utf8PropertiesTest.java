package vn.polycafe.config;

import java.util.Properties;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Utf8PropertiesTest {
    @Test void bootstrapNameSurvivesJavaPropertiesLoading() throws Exception {
        var properties = new Properties();
        try (var stream = getClass().getResourceAsStream("/application.properties")) {
            assertNotNull(stream);
            // Properties.load(InputStream) reads ISO-8859-1, not UTF-8.
            properties.load(stream);
        }
        assertEquals("${BOOTSTRAP_FULL_NAME:Ch\u1ee7 qu\u00e1n PolyCafe}",
            properties.getProperty("app.bootstrap.full-name"));
    }
}