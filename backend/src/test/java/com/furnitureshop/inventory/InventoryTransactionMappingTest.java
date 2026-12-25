package com.furnitureshop.inventory;

import com.furnitureshop.material.Material;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumns;
import org.hibernate.annotations.Immutable;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.Repository;

import java.lang.reflect.Field;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryTransactionMappingTest {

    @Test
    void transactionIsImmutableAndBranchScopedToItsMaterial() throws Exception {
        assertNotNull(InventoryTransaction.class.getAnnotation(Immutable.class));

        Field branchId = InventoryTransaction.class.getDeclaredField("branchId");
        assertEquals("branch_id", branchId.getAnnotation(Column.class).name());

        Field material = InventoryTransaction.class.getDeclaredField("material");
        JoinColumns joins = material.getAnnotation(JoinColumns.class);
        assertNotNull(joins);
        assertEquals(2, joins.value().length);
        assertTrue(Arrays.stream(joins.value()).anyMatch(join ->
                join.name().equals("material_id")
                        && join.referencedColumnName().equals("id")
                        && !join.insertable() && !join.updatable()
        ));
        assertTrue(Arrays.stream(joins.value()).anyMatch(join ->
                join.name().equals("branch_id")
                        && join.referencedColumnName().equals("branch_id")
                        && !join.insertable() && !join.updatable()
        ));

        Field materialId = InventoryTransaction.class.getDeclaredField("materialId");
        assertEquals("material_id", materialId.getAnnotation(Column.class).name());
    }

    @Test
    void repositoryExposesReadOperationsWithoutMutationMethods() {
        assertTrue(Repository.class.isAssignableFrom(InventoryTransactionRepository.class));
        assertFalse(Arrays.stream(InventoryTransactionRepository.class.getMethods())
                .anyMatch(method -> method.getName().startsWith("delete")
                        || method.getName().startsWith("update")));
        assertTrue(Arrays.stream(InventoryTransactionRepository.class.getMethods())
                .anyMatch(method -> method.getName().equals("saveAndFlush")));
    }

    @Test
    void materialReorderLevelDefaultsToZeroWithMatchingColumnPrecision() throws Exception {
        Field reorderLevel = Material.class.getDeclaredField("reorderLevel");
        Column column = reorderLevel.getAnnotation(Column.class);
        assertEquals("reorder_level", column.name());
        assertEquals(15, column.precision());
        assertEquals(3, column.scale());

        var constructor = Material.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        Material material = constructor.newInstance();
        var getter = Material.class.getMethod("getReorderLevel");
        assertEquals(0, ((java.math.BigDecimal) getter.invoke(material)).signum());
    }
}
