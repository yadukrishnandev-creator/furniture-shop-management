package com.furnitureshop.inventory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InventoryControllerTest {

    private final InventoryQueryService queryService = mock(InventoryQueryService.class);
    private final ProductInventoryQueryService productQueryService =
            mock(ProductInventoryQueryService.class);
    private final InventoryWorkflowService workflowService =
            mock(InventoryWorkflowService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new InventoryController(
                        queryService,
                        productQueryService,
                        workflowService
                ))
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void inventoryAndLowStockEndpointsReturnPagedDtos() throws Exception {
        InventoryMaterialResponse material = new InventoryMaterialResponse(
                10L,
                "Pine",
                "WoodCo",
                "Grade A",
                "kg",
                new BigDecimal("2.000"),
                new BigDecimal("3.000"),
                1L,
                "TST",
                "Test Branch"
        );
        when(queryService.inventory(eq(1L), any(), eq("manager")))
                .thenReturn(new PageImpl<>(List.of(material), PageRequest.of(0, 20), 1));
        when(queryService.lowStock(eq(1L), any(), eq("manager")))
                .thenReturn(new PageImpl<>(List.of(material), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/inventory")
                        .param("branchId", "1")
                        .principal(principal("manager")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].materialId").value(10))
                .andExpect(jsonPath("$.content[0].stock").value(2.0))
                .andExpect(jsonPath("$.content[0].branchName").value("Test Branch"));

        mockMvc.perform(get("/api/inventory/low-stock")
                        .param("branchId", "1")
                        .principal(principal("manager")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].reorderLevel").value(3.0));

        verify(queryService).inventory(eq(1L), any(), eq("manager"));
        verify(queryService).lowStock(eq(1L), any(), eq("manager"));
    }

    @Test
    void transactionEndpointPassesFiltersAndPaginationToQueryService() throws Exception {
        when(queryService.transactions(
                eq(1L),
                eq(10L),
                eq(InventoryTransactionType.STOCK_OUT),
                eq(java.time.LocalDate.of(2026, 12, 1)),
                eq(java.time.LocalDate.of(2026, 12, 25)),
                any(),
                eq("staff")
        )).thenReturn(new PageImpl<>(
                List.of(new InventoryMovementResponse(
                        20L,
                        1L,
                        10L,
                        InventoryTransactionType.STOCK_OUT,
                        new BigDecimal("1.000"),
                        new BigDecimal("3.000"),
                        new BigDecimal("2.000"),
                        InventoryReferenceType.SALE,
                        50L,
                        null,
                        null
                )),
                PageRequest.of(2, 7),
                15
        ));

        mockMvc.perform(get("/api/inventory/transactions")
                        .param("branchId", "1")
                        .param("materialId", "10")
                        .param("transactionType", "STOCK_OUT")
                        .param("fromDate", "2026-12-01")
                        .param("toDate", "2026-12-25")
                        .param("page", "2")
                        .param("size", "7")
                        .principal(principal("staff")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        verify(queryService).transactions(
                eq(1L),
                eq(10L),
                eq(InventoryTransactionType.STOCK_OUT),
                eq(java.time.LocalDate.of(2026, 12, 1)),
                eq(java.time.LocalDate.of(2026, 12, 25)),
                org.mockito.ArgumentMatchers.argThat(pageable ->
                        pageable.getPageNumber() == 2 && pageable.getPageSize() == 7
                ),
                eq("staff")
        );
    }

    @Test
    void materialDetailsEndpointPassesBranchScopeAndPrincipal() throws Exception {
        InventoryMaterialResponse material = new InventoryMaterialResponse(
                10L,
                "Pine",
                "WoodCo",
                "Grade A",
                "kg",
                new BigDecimal("2.000"),
                new BigDecimal("3.000"),
                1L,
                "TST",
                "Test Branch"
        );
        when(queryService.material(10L, 1L, "staff")).thenReturn(material);

        mockMvc.perform(get("/api/inventory/10")
                        .param("branchId", "1")
                        .principal(principal("staff")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.materialId").value(10))
                .andExpect(jsonPath("$.stock").value(2.0));

        verify(queryService).material(10L, 1L, "staff");
    }

    @Test
    void adjustmentAndIssueEndpointsDelegateValidatedDtos() throws Exception {
        InventoryMovementResponse movement = new InventoryMovementResponse(
                20L,
                1L,
                10L,
                InventoryTransactionType.ADJUSTMENT,
                new BigDecimal("1.000"),
                new BigDecimal("2.000"),
                new BigDecimal("3.000"),
                InventoryReferenceType.MANUAL_ADJUSTMENT,
                null,
                "Count correction",
                null
        );
        when(workflowService.adjustStock(any(InventoryAdjustmentRequest.class), eq("admin")))
                .thenReturn(movement);
        when(workflowService.issueMaterial(any(MaterialIssueRequest.class), eq("manager")))
                .thenReturn(movement);

        mockMvc.perform(post("/api/inventory/adjust")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"branchId":1,"materialId":10,"quantityChange":1.000,
                                 "reason":"Count correction"}
                                """)
                        .principal(principal("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionType").value("ADJUSTMENT"))
                .andExpect(jsonPath("$.newStock").value(3.0));

        mockMvc.perform(post("/api/inventory/issue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"branchId":1,"materialId":10,"quantity":1.000}
                                """)
                        .principal(principal("manager")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(20));
    }

    @Test
    void adjustmentEndpointRejectsInvalidRequestBody() throws Exception {
        mockMvc.perform(post("/api/inventory/adjust")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"branchId":1,"materialId":10,"quantityChange":0,"reason":"  "}
                                """)
                        .principal(principal("admin")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unauthorizedAdjustmentAndIssueRequestsReturnForbidden() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
                .when(workflowService)
                .adjustStock(any(InventoryAdjustmentRequest.class), eq("staff"));
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
                .when(workflowService)
                .issueMaterial(any(MaterialIssueRequest.class), eq("staff"));

        mockMvc.perform(post("/api/inventory/adjust")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"branchId":1,"materialId":10,"quantityChange":1.000,
                                 "reason":"Count correction"}
                                """)
                        .principal(principal("staff")))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/inventory/issue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"branchId":1,"materialId":10,"quantity":1.000}
                                """)
                        .principal(principal("staff")))
                .andExpect(status().isForbidden());
    }

    @Test
    void productStockEndpointsDelegateProductDtosAndFilters() throws Exception {
        ProductStockResponse stock = new ProductStockResponse(
                1L,
                "TST",
                "Test Branch",
                15L,
                "SOFA-015",
                "Oak sofa",
                com.furnitureshop.product.ProductCategory.LIVING_ROOM,
                8L,
                true
        );
        ProductInventoryMovementResponse movement =
                new ProductInventoryMovementResponse(
                        30L,
                        1L,
                        15L,
                        "Oak sofa",
                        ProductInventoryTransactionType.STOCK_IN,
                        8L,
                        0L,
                        8L,
                        ProductInventoryReferenceType.MANUAL_RECEIPT,
                        501L,
                        null,
                        "admin",
                        java.time.LocalDateTime.of(2026, 1, 2, 3, 4)
                );
        when(productQueryService.stock(15L, 1L, "staff")).thenReturn(stock);
        when(productQueryService.transactions(
                eq(1L),
                eq(15L),
                eq(ProductInventoryTransactionType.STOCK_IN),
                eq(java.time.LocalDate.of(2026, 1, 1)),
                eq(java.time.LocalDate.of(2026, 1, 31)),
                any(),
                eq("staff")
        )).thenReturn(new PageImpl<>(
                List.of(movement),
                PageRequest.of(0, 5),
                1
        ));
        when(workflowService.productStockIn(
                any(ProductStockInRequest.class),
                eq("manager")
        )).thenReturn(movement);

        mockMvc.perform(get("/api/inventory/products/15")
                        .param("branchId", "1")
                        .principal(principal("staff")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(15))
                .andExpect(jsonPath("$.quantity").value(8));

        mockMvc.perform(get("/api/inventory/products/transactions")
                        .param("branchId", "1")
                        .param("productId", "15")
                        .param("transactionType", "STOCK_IN")
                        .param("fromDate", "2026-01-01")
                        .param("toDate", "2026-01-31")
                        .param("size", "5")
                        .principal(principal("staff")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].productName").value("Oak sofa"));

        mockMvc.perform(post("/api/inventory/products/stock-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"branchId":1,"productId":15,"quantity":8,
                                 "referenceType":"MANUAL_RECEIPT","referenceId":501}
                                """)
                        .principal(principal("manager")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value(15))
                .andExpect(jsonPath("$.newStock").value(8));

        verify(productQueryService).stock(15L, 1L, "staff");
        verify(productQueryService).transactions(
                eq(1L),
                eq(15L),
                eq(ProductInventoryTransactionType.STOCK_IN),
                eq(java.time.LocalDate.of(2026, 1, 1)),
                eq(java.time.LocalDate.of(2026, 1, 31)),
                org.mockito.ArgumentMatchers.argThat(pageable ->
                        pageable.getPageSize() == 5
                ),
                eq("staff")
        );
        verify(workflowService).productStockIn(
                any(ProductStockInRequest.class),
                eq("manager")
        );
    }

    @Test
    void productStockMutationRequestRequiresReference() throws Exception {
        mockMvc.perform(post("/api/inventory/products/stock-out")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"branchId":1,"productId":15,"quantity":1}
                                """)
                        .principal(principal("manager")))
                .andExpect(status().isBadRequest());
    }

    private static Principal principal(String username) {
        return () -> username;
    }
}
