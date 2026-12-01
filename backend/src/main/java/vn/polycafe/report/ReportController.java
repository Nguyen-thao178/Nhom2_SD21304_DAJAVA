package vn.polycafe.report;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.polycafe.auth.StaffUser;
import vn.polycafe.services.RevenueService;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {
    private final RevenueService revenue;

    public ReportController(RevenueService revenue) {
        this.revenue = revenue;
    }

    @GetMapping("/revenue")
    public Object report(@RequestParam LocalDate from, @RequestParam LocalDate to,
            @RequestParam(required = false) UUID branch, @AuthenticationPrincipal StaffUser actor) {
        return revenue.report(from, to, branch, actor);
    }

    @GetMapping("/top-drinks")
    public Object topDrinks(@RequestParam LocalDate from, @RequestParam LocalDate to,
            @RequestParam(required = false) UUID branch,
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(defaultValue = "drink") String kind,
            @AuthenticationPrincipal StaffUser actor) {
        return revenue.topDrinks(from, to, branch, limit, kind, actor);
    }
}
