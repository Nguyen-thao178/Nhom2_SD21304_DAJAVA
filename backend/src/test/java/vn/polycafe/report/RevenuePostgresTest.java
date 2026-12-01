package vn.polycafe.report;

import com.fasterxml.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.polycafe.auth.StaffUser;
import vn.polycafe.dao.OperationRepository;
import vn.polycafe.services.*;
import static org.junit.jupiter.api.Assertions.*;

/** Opt-in, read-only check against the configured PostgreSQL; no fixture writes. */
@EnabledIfSystemProperty(named = "polycafe.pgtest", matches = "true")
class RevenuePostgresTest {
    @Test void reportRunsOnPostgresWithCurrentAndEmptyPeriods() throws Exception {
        Properties local = new Properties();
        try (var reader = Files.newBufferedReader(Path.of("application-local.properties"), StandardCharsets.UTF_8)) {
            local.load(reader);
        }
        var source = new DriverManagerDataSource(local.getProperty("spring.datasource.url"),
            local.getProperty("spring.datasource.username"), local.getProperty("spring.datasource.password"));
        var jdbc = new JdbcTemplate(source);
        var db = new OperationRepository(jdbc, JsonMapper.builder().findAndAddModules().build());
        var service = new RevenueService(db, new AccessService(db));
        var transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
        transaction.setReadOnly(true);
        transaction.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_REPEATABLE_READ);
        var actor = new StaffUser(UUID.randomUUID(), "report-read-test", "Read test", 0, Set.of("sysadmin"), true);
        transaction.executeWithoutResult(status -> {
            var report = service.report(LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 1), null, actor);
            assertInstanceOf(List.class, report.get("daily"));
            assertInstanceOf(List.class, report.get("collections"));
            var meta = (Map<?, ?>) report.get("meta");
            assertEquals("[from,to)", meta.get("interval"));
            assertNotNull(meta.get("basis"));
            assertNotNull(meta.get("validUntil"));
            var empty = service.report(LocalDate.of(9900, 1, 1), LocalDate.of(9900, 1, 2), null, actor);
            assertTrue(((List<?>) empty.get("daily")).isEmpty());
            assertTrue(((Collection<?>) ((Map<?, ?>) empty.get("meta")).get("warnings")).contains("EMPTY_PERIOD"));
        });
    }
}
