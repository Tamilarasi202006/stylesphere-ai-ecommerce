package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.controller.ProductController;
import com.stylesphere.dto.PageResponse;
import com.stylesphere.dto.ProductResponse;
import com.stylesphere.exception.GlobalExceptionHandler;
import com.stylesphere.repository.CategoryRepository;
import com.stylesphere.repository.ProductRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.security.CustomUserDetailsService;
import com.stylesphere.security.JwtAccessDeniedHandler;
import com.stylesphere.security.JwtAuthenticationEntryPoint;
import com.stylesphere.security.JwtAuthenticationFilter;
import com.stylesphere.security.JwtService;
import com.stylesphere.security.SecurityConfig;
import com.stylesphere.service.ProductService;
import com.stylesphere.service.impl.ProductServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Tests for GET /api/products search, filters, sorting, and validation rules.
 */
@WebMvcTest(controllers = ProductController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void getProductsWithNoParamsIsPublicAndUsesDefaults() throws Exception {
        ProductResponse sample = new ProductResponse(
                1L, "Linen Shirt", "Summer shirt",
                new BigDecimal("49.99"), new BigDecimal("10.00"), 15,
                "StyleBrand", "White", "M", null,
                2L, "Shirts",
                LocalDateTime.of(2026, 12, 20, 10, 0),
                LocalDateTime.of(2026, 12, 20, 10, 0));

        when(productService.search(null, null, null, null, null, null, null, "newest", 0, 10))
                .thenReturn(new PageResponse<>(List.of(sample), 0, 1, 1));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Linen Shirt"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.totalItems").value(1));

        verify(productService).search(null, null, null, null, null, null, null, "newest", 0, 10);
    }

    @Test
    void getProductsPassesAllFiltersAndSortToService() throws Exception {
        when(productService.search(
                "linen", 2L, new BigDecimal("20"), new BigDecimal("100"),
                "white", "M", "StyleBrand", "rating_desc", 1, 20))
                .thenReturn(new PageResponse<>(List.of(), 1, 0, 0));

        mockMvc.perform(get("/api/products")
                        .param("q", "linen")
                        .param("categoryId", "2")
                        .param("minPrice", "20")
                        .param("maxPrice", "100")
                        .param("color", "white")
                        .param("productSize", "M")
                        .param("brand", "StyleBrand")
                        .param("sort", "rating_desc")
                        .param("page", "1")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1));

        verify(productService).search(
                "linen", 2L, new BigDecimal("20"), new BigDecimal("100"),
                "white", "M", "StyleBrand", "rating_desc", 1, 20);
    }

    @Test
    void invalidSortOrPriceRangeReturns400ApiError() throws Exception {
        String expectedError =
                "Invalid sort value 'bogus'. Allowed values: newest, oldest, price_asc, price_desc, rating_desc, name_asc, name_desc";
        when(productService.search(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                eq("bogus"), eq(0), eq(10)))
                .thenThrow(new IllegalArgumentException(expectedError));

        mockMvc.perform(get("/api/products").param("sort", "bogus"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(expectedError));

        when(productService.search(
                isNull(), isNull(), eq(new BigDecimal("100")), eq(new BigDecimal("20")),
                isNull(), isNull(), isNull(), eq("newest"), eq(0), eq(10)))
                .thenThrow(new IllegalArgumentException("minPrice must not exceed maxPrice"));

        mockMvc.perform(get("/api/products")
                        .param("minPrice", "100")
                        .param("maxPrice", "20"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("minPrice must not exceed maxPrice"));
    }

    @Test
    void serviceClampsPageSizeTo50AndValidatesArguments() {
        ProductRepository productRepo = mock(ProductRepository.class);
        CategoryRepository categoryRepo = mock(CategoryRepository.class);
        ProductServiceImpl service = new ProductServiceImpl(productRepo, categoryRepo);

        when(productRepo.searchProducts(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(Page.empty());

        service.search(null, null, null, null, null, null, null, "newest", 0, 500);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepo).searchProducts(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), pageableCaptor.capture());
        assertEquals(50, pageableCaptor.getValue().getPageSize());

        service.search(null, null, null, null, null, null, null, "oldest", 0, 10);
        service.search(null, null, null, null, null, null, null, "name_desc", 0, 10);

        when(productRepo.searchProductsOrderByRatingDesc(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(Page.empty());
        service.search(null, null, null, null, null, null, null, "rating_desc", 0, 0);
        verify(productRepo).searchProductsOrderByRatingDesc(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class));

        assertThrows(IllegalArgumentException.class,
                () -> service.search(null, null, null, null, null, null, null, "newest", -1, 10));
        assertThrows(IllegalArgumentException.class,
                () -> service.search(null, null, new BigDecimal("-1"), null, null, null, null, "newest", 0, 10));
        assertThrows(IllegalArgumentException.class,
                () -> service.search(null, null, null, new BigDecimal("-5"), null, null, null, "newest", 0, 10));
        assertThrows(IllegalArgumentException.class,
                () -> service.search(null, null, new BigDecimal("50"), new BigDecimal("10"), null, null, null, "newest", 0, 10));
        assertThrows(IllegalArgumentException.class,
                () -> service.search(null, null, null, null, null, null, null, "invalid_sort", 0, 10));
    }

    @Test
    void corsPreflightAllowsConfiguredOriginAndRejectsUnknownOrigin() throws Exception {
        mockMvc.perform(options("/api/products")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        mockMvc.perform(options("/api/products")
                        .header("Origin", "http://evil.example.com")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
