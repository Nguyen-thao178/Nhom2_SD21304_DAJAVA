package vn.polycafe.catalog;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.polycafe.auth.StaffUser;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {
    private final ProductService service;

    public CategoryController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    public List<Category> list(@RequestParam(defaultValue = "") String q) {
        return service.listCategories(q);
    }

    @GetMapping("/{categoryCode}")
    public Category get(@PathVariable String categoryCode) {
        return service.getCategory(categoryCode);
    }

    @RequestMapping(value = "/{categoryCode}", method = { RequestMethod.PUT, RequestMethod.PATCH }, consumes = "application/json")
    public Category rename(@PathVariable String categoryCode, @Valid @RequestBody CategoryInput body,
            @AuthenticationPrincipal StaffUser user) {
        return service.renameCategory(categoryCode, body, user);
    }
}
