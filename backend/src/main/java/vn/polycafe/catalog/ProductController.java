package vn.polycafe.catalog;

import java.time.OffsetDateTime;
import java.util.*;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import vn.polycafe.auth.StaffUser;
import vn.polycafe.common.PageResponse;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {
    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<Product> list(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String categoryCode,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.list(q, categoryCode, status, page, size);
    }

    @GetMapping("/{id}")
    public Product get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping(consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public Product create(@Valid @RequestBody ProductInput body, @AuthenticationPrincipal StaffUser user) {
        return service.create(body, user);
    }

    @RequestMapping(value = "/{id}", method = { RequestMethod.PUT, RequestMethod.PATCH }, consumes = "application/json")
    public Product update(@PathVariable UUID id, @Valid @RequestBody ProductInput body,
            @RequestHeader(value = "X-Expected-Updated-At", required = false) OffsetDateTime expectedUpdatedAt,
            @AuthenticationPrincipal StaffUser user) {
        return service.update(id, body, expectedUpdatedAt, user);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable UUID id, @AuthenticationPrincipal StaffUser user) {
        service.archive(id, user);
    }
}
