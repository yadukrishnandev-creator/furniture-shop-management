package com.furnitureshop.sales;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class SalesInvoiceSequenceId implements Serializable {

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "fiscal_period", nullable = false, length = 9)
    private String fiscalPeriod;

    protected SalesInvoiceSequenceId() {
    }

    public SalesInvoiceSequenceId(Long branchId, String fiscalPeriod) {
        this.branchId = Objects.requireNonNull(branchId, "Branch ID is required");
        this.fiscalPeriod = Objects.requireNonNull(
                fiscalPeriod,
                "Fiscal period is required"
        );
    }

    public Long getBranchId() {
        return branchId;
    }

    public String getFiscalPeriod() {
        return fiscalPeriod;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SalesInvoiceSequenceId that)) {
            return false;
        }
        return Objects.equals(branchId, that.branchId)
                && Objects.equals(fiscalPeriod, that.fiscalPeriod);
    }

    @Override
    public int hashCode() {
        return Objects.hash(branchId, fiscalPeriod);
    }
}
