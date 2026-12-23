package com.stylesphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stylesphere.config.UploadWebConfig;
import com.stylesphere.controller.AdminProductImageController;
import com.stylesphere.dto.ProductResponse;
import com.stylesphere.entity.Product;
import com.stylesphere.entity.Role;
import com.stylesphere.entity.User;
import com.stylesphere.exception.GlobalExceptionHandler;
import com.stylesphere.exception.ResourceNotFoundException;
import com.stylesphere.repository.ProductRepository;
import com.stylesphere.repository.UserRepository;
import com.stylesphere.security.CustomUserDetailsService;
import com.stylesphere.security.JwtAccessDeniedHandler;
import com.stylesphere.security.JwtAuthenticationEntryPoint;
import com.stylesphere.security.JwtAuthenticationFilter;
import com.stylesphere.security.JwtService;
import com.stylesphere.security.SecurityConfig;
import com.stylesphere.service.ProductImageService;
import com.stylesphere.service.StorageService;
import com.stylesphere.service.impl.LocalStorageService;
import com.stylesphere.service.impl.ProductImageServiceImpl;
import jakarta.servlet.FilterChain;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Tests for POST /api/admin/products/{productId}/image and LocalStorageService validation.
 */
@WebMvcTest(controllers = AdminProductImageController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        CustomUserDetailsService.class,
        JwtAuthenticationFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ProductImageControllerTest {

    // Minimal valid 8-byte PNG signature
    private static final byte[] PNG_BYTES = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00
    };

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ProductImageService productImageService;

    @MockitoBean
    private UserRepository userRepository;

    private String adminToken;
    private String customerToken;

    @BeforeEach
    void setUp() {
        User admin = new User();
        admin.setId(1L);
        admin.setName("Admin");
        admin.setEmail("admin@example.com");
        admin.setPasswordHash("$2a$10$dummybcryptpasswordhashvalue");
        admin.setRole(Role.ADMIN);

        User customer = new User();
        customer.setId(2L);
        customer.setName("Alice");
        customer.setEmail("alice@example.com");
        customer.setPasswordHash("$2a$10$dummybcryptpasswordhashvalue");
        customer.setRole(Role.CUSTOMER);

        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(customer));
        adminToken = jwtService.generateToken(admin);
        customerToken = jwtService.generateToken(customer);
    }

    @Test
    void uploadValidImageReturns200ForAdmin() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", PNG_BYTES);
        ProductResponse response = new ProductResponse(
                10L, "Silk Dress", "Desc", new BigDecimal("120.00"), BigDecimal.ZERO,
                5, "StyleBrand", "Red", "M", "/uploads/products/test.png",
                1L, "Dresses", LocalDateTime.now(), LocalDateTime.now());

        when(productImageService.uploadProductImage(eq(10L), any())).thenReturn(response);

        mockMvc.perform(multipart("/api/admin/products/10/image")
                        .file(file)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").value("/uploads/products/test.png"));
    }

    @Test
    void uploadImageReturns403ForNonAdmin() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", PNG_BYTES);

        mockMvc.perform(multipart("/api/admin/products/10/image")
                        .file(file)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void uploadImageReturns404ForMissingProduct() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", PNG_BYTES);
        when(productImageService.uploadProductImage(eq(999L), any()))
                .thenThrow(new ResourceNotFoundException("Product", 999L));

        mockMvc.perform(multipart("/api/admin/products/999/image")
                        .file(file)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void uploadWrongTypeReturns400() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "doc.txt", "text/plain", "hello".getBytes());
        when(productImageService.uploadProductImage(eq(10L), any()))
                .thenThrow(new IllegalArgumentException("Only JPEG, PNG, and WebP images are allowed"));

        mockMvc.perform(multipart("/api/admin/products/10/image")
                        .file(file)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void uploadTooBigReturns413() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", PNG_BYTES);
        when(productImageService.uploadProductImage(eq(10L), any()))
                .thenThrow(new MaxUploadSizeExceededException(LocalStorageService.MAX_FILE_SIZE_BYTES));

        mockMvc.perform(multipart("/api/admin/products/10/image")
                        .file(file)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.status").value(413));
    }

    @Test
    void orphanFileIsDeletedWhenProductSaveFails() {
        ProductRepository productRepo = mock(ProductRepository.class);
        StorageService storage = mock(StorageService.class);
        ProductImageServiceImpl service = new ProductImageServiceImpl(productRepo, storage);

        Product product = new Product();
        product.setId(10L);
        product.setImageUrl("/uploads/products/old.png");

        MockMultipartFile file = new MockMultipartFile("file", "new.png", "image/png", PNG_BYTES);
        when(productRepo.findById(10L)).thenReturn(Optional.of(product));
        when(storage.store(file, "products")).thenReturn("/uploads/products/new-uuid.png");
        when(productRepo.saveAndFlush(product)).thenThrow(new RuntimeException("DB error"));

        assertThrows(RuntimeException.class, () -> service.uploadProductImage(10L, file));
        verify(storage).deleteByUrl("/uploads/products/new-uuid.png");
    }

    @Test
    void uploadsNoSniffFilterSetsHeader() throws Exception {
        UploadWebConfig config = new UploadWebConfig("uploads");
        var filterBean = config.uploadsNoSniffFilter();
        assertTrue(filterBean.getUrlPatterns().contains("/uploads/*"));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/uploads/products/test.png");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filterBean.getFilter().doFilter(request, response, chain);

        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
        verify(chain).doFilter(request, response);
    }

    @Test
    void localStorageServiceStoresDeletesAndValidatesFiles(@TempDir Path tempDir) {
        LocalStorageService storage = new LocalStorageService(tempDir.toString());

        // Valid PNG stored with UUID filename under /uploads/products/
        MockMultipartFile validPng = new MockMultipartFile("file", "../../evil.png", "image/png", PNG_BYTES);
        String url = storage.store(validPng, "products");
        assertTrue(url.startsWith("/uploads/products/"));
        assertTrue(url.endsWith(".png"));
        assertFalse(url.contains("evil"));

        Path storedFile = tempDir.resolve(url.substring("/uploads/".length()));
        assertTrue(Files.exists(storedFile));

        // External URL, backslash, and '..' paths are ignored; valid local /uploads/ file is deleted
        storage.deleteByUrl("https://cdn.example.com/photo.png");
        storage.deleteByUrl("/uploads/products\\..\\secret.png");
        storage.deleteByUrl("/uploads/../secret.png");
        assertTrue(Files.exists(storedFile));
        storage.deleteByUrl(url);
        assertFalse(Files.exists(storedFile));

        // Wrong content type rejected
        MockMultipartFile textFile = new MockMultipartFile("file", "note.txt", "text/plain", "hi".getBytes());
        assertThrows(IllegalArgumentException.class, () -> storage.store(textFile, "products"));

        // Fake content type with bad magic bytes rejected
        MockMultipartFile fakePng = new MockMultipartFile("file", "fake.png", "image/png", "not-a-png".getBytes());
        assertThrows(IllegalArgumentException.class, () -> storage.store(fakePng, "products"));

        // Oversized (> 5 MB) throws MaxUploadSizeExceededException (mapped to 413)
        byte[] tooBig = new byte[(int) LocalStorageService.MAX_FILE_SIZE_BYTES + 1];
        System.arraycopy(PNG_BYTES, 0, tooBig, 0, PNG_BYTES.length);
        MockMultipartFile bigFile = new MockMultipartFile("file", "big.png", "image/png", tooBig);
        assertThrows(MaxUploadSizeExceededException.class, () -> storage.store(bigFile, "products"));

        assertEquals(0, tempDir.resolve("products").toFile().list().length);
    }
}
