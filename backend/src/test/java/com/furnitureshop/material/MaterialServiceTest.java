package com.furnitureshop.material;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.branch.BranchRepository;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import com.furnitureshop.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaterialServiceTest {

    @Mock
    private MaterialRepository materialRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BranchRepository branchRepository;

    @InjectMocks
    private MaterialService materialService;

    private Branch branch;
    private User manager;

    @BeforeEach
    void setUp() throws Exception {
        branch = new Branch("TST", "Test Branch", "Test address");
        setField(branch, "id", 1L);
        manager = new User("manager", "hash", Role.BRANCH_MANAGER, branch);
        when(userRepository.findByUsername("manager"))
                .thenReturn(Optional.of(manager));
        when(branchRepository.findById(1L)).thenReturn(Optional.of(branch));
    }

    @Test
    void createMaterialAlwaysStartsAtZeroStock() {
        assertFalse(Arrays.stream(CreateMaterialRequest.class.getRecordComponents())
                .anyMatch(component -> component.getName().equals("stock")));
        when(materialRepository
                .existsByBranch_IdAndNameAndBrandAndSpecificationAndUnit(
                        1L,
                        "Pine",
                        "WoodCo",
                        "Grade A",
                        "kg"
                )).thenReturn(false);
        when(materialRepository.save(any(Material.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MaterialResponse response = materialService.createMaterial(
                new CreateMaterialRequest(
                        "Pine",
                        "WoodCo",
                        "Grade A",
                        "kg",
                        new BigDecimal("4.00"),
                        1L
                ),
                "manager"
        );

        assertEquals(BigDecimal.ZERO, response.stock());
    }

    @Test
    void materialUpdatePreservesStockAndUpdatesReorderLevel() throws Exception {
        Material material = new Material(
                "Pine",
                "WoodCo",
                "Grade A",
                "kg",
                new BigDecimal("4.00"),
                branch,
                manager
        );
        setField(material, "id", 10L);
        setField(material, "version", 0L);
        material.increaseStock(new BigDecimal("12.500"), manager);
        when(materialRepository.findByIdAndBranch_Id(10L, 1L))
                .thenReturn(Optional.of(material));
        when(materialRepository
                .existsByBranch_IdAndNameAndBrandAndSpecificationAndUnitAndIdNot(
                        1L,
                        "Pine Updated",
                        "WoodCo",
                        "Grade A",
                        "kg",
                        10L
                )).thenReturn(false);
        when(materialRepository.saveAndFlush(material)).thenReturn(material);

        MaterialResponse response = materialService.updateMaterial(
                10L,
                new UpdateMaterialRequest(
                        "Pine Updated",
                        "WoodCo",
                        "Grade A",
                        "kg",
                        new BigDecimal("5.00"),
                        BigDecimal.ZERO,
                        new BigDecimal("2.250"),
                        1L,
                        0L
                ),
                "manager"
        );

        assertEquals(new BigDecimal("12.500"), response.stock());
        assertEquals(new BigDecimal("2.250"), response.reorderLevel());
    }

    @Test
    void omittedReorderLevelPreservesCurrentValue() throws Exception {
        Material material = new Material(
                "Pine",
                "WoodCo",
                "Grade A",
                "kg",
                new BigDecimal("4.00"),
                branch,
                manager
        );
        setField(material, "id", 10L);
        setField(material, "version", 0L);
        material.updateMaterial(
                "Pine",
                "WoodCo",
                "Grade A",
                "kg",
                new BigDecimal("4.00"),
                new BigDecimal("1.500"),
                manager
        );
        when(materialRepository.findByIdAndBranch_Id(10L, 1L))
                .thenReturn(Optional.of(material));
        when(materialRepository
                .existsByBranch_IdAndNameAndBrandAndSpecificationAndUnitAndIdNot(
                        1L,
                        "Pine Updated",
                        "WoodCo",
                        "Grade A",
                        "kg",
                        10L
                )).thenReturn(false);
        when(materialRepository.saveAndFlush(material)).thenReturn(material);

        MaterialResponse response = materialService.updateMaterial(
                10L,
                new UpdateMaterialRequest(
                        "Pine Updated",
                        "WoodCo",
                        "Grade A",
                        "kg",
                        new BigDecimal("5.00"),
                        BigDecimal.ZERO,
                        null,
                        1L,
                        0L
                ),
                "manager"
        );

        assertEquals(new BigDecimal("1.500"), response.reorderLevel());
    }

    private static void setField(Object target, String name, Object value)
            throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
