package com.furnitureshop.inventory;

import com.furnitureshop.branch.Branch;
import com.furnitureshop.material.Material;
import com.furnitureshop.user.Role;
import com.furnitureshop.user.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InventoryTransactionTest {

    @Test
    void adjustmentTransactionRejectsMissingBlankAndWhitespaceReasons() throws Exception {
        Branch branch = new Branch("TST", "Test Branch", "Test address");
        setId(branch, 1L);
        User user = new User("manager", "hash", Role.BRANCH_MANAGER, branch);
        Material material = new Material(
                "Pine",
                "WoodCo",
                "Grade A",
                "kg",
                new BigDecimal("4.00"),
                branch,
                user
        );
        setId(material, 10L);

        assertInvalidReason(branch, material, user, null);
        assertInvalidReason(branch, material, user, "");
        assertInvalidReason(branch, material, user, " \t ");
    }

    @Test
    void adjustmentReasonIsTrimmedBeforeBeingRecorded() throws Exception {
        Branch branch = new Branch("TST", "Test Branch", "Test address");
        setId(branch, 1L);
        User user = new User("manager", "hash", Role.BRANCH_MANAGER, branch);
        Material material = new Material(
                "Pine",
                "WoodCo",
                "Grade A",
                "kg",
                new BigDecimal("4.00"),
                branch,
                user
        );
        setId(material, 10L);

        InventoryTransaction transaction = new InventoryTransaction(
                branch,
                material,
                InventoryTransactionType.ADJUSTMENT,
                BigDecimal.ONE,
                BigDecimal.ZERO,
                BigDecimal.ONE,
                InventoryReferenceType.MANUAL_ADJUSTMENT,
                null,
                "  Count correction  ",
                user
        );

        assertEquals("Count correction", transaction.getReason());
    }

    private static void assertInvalidReason(
            Branch branch,
            Material material,
            User user,
            String reason
    ) {
        assertThrows(
                IllegalArgumentException.class,
                () -> new InventoryTransaction(
                        branch,
                        material,
                        InventoryTransactionType.ADJUSTMENT,
                        BigDecimal.ONE,
                        BigDecimal.ZERO,
                        BigDecimal.ONE,
                        InventoryReferenceType.MANUAL_ADJUSTMENT,
                        null,
                        reason,
                        user
                )
        );
    }

    private static void setId(Object entity, Long id) throws Exception {
        Field idField = entity.getClass().getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(entity, id);
    }
}
