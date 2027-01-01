
package com.furnitureshop.quotation;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class QuotationSequenceId implements Serializable {

    @Column(name = "branch_id")
    private Long branchId;

    @Column(name = "quotation_year")
    private Integer quotationYear;

    protected QuotationSequenceId() {
    }

    public QuotationSequenceId(Long branchId, Integer quotationYear) {
        this.branchId = Objects.requireNonNull(branchId);
        this.quotationYear = Objects.requireNonNull(quotationYear);
    }

    public Long getBranchId() {
        return branchId;
    }

    public Integer getQuotationYear() {
        return quotationYear;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) return true;
        if (!(object instanceof QuotationSequenceId that)) return false;

        return Objects.equals(branchId, that.branchId)
                && Objects.equals(quotationYear, that.quotationYear);
    }

    @Override
    public int hashCode() {
        return Objects.hash(branchId, quotationYear);
    }
}
