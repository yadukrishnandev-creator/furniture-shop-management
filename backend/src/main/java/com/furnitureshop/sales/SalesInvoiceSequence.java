package com.furnitureshop.sales;

import com.furnitureshop.branch.Branch;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.Objects;

@Entity
@Table(name = "sales_invoice_sequences")
public class SalesInvoiceSequence {

    @EmbeddedId
    private SalesInvoiceSequenceId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("branchId")
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @Column(name = "last_sequence", nullable = false)
    private long lastSequence;

    @Version
    @Column(nullable = false)
    private Long version;

    protected SalesInvoiceSequence() {
    }

    public SalesInvoiceSequence(Branch branch, String fiscalPeriod) {
        this.branch = Objects.requireNonNull(branch, "Branch is required");
        if (branch.getId() == null) {
            throw new IllegalArgumentException("Branch must be persisted");
        }
        this.id = new SalesInvoiceSequenceId(branch.getId(), fiscalPeriod);
        this.lastSequence = 0;
    }

    public long allocateNext() {
        if (lastSequence == Long.MAX_VALUE) {
            throw new IllegalStateException("Invoice sequence is exhausted");
        }
        return ++lastSequence;
    }

    public SalesInvoiceSequenceId getId() {
        return id;
    }

    public Branch getBranch() {
        return branch;
    }

    public long getLastSequence() {
        return lastSequence;
    }

    public Long getVersion() {
        return version;
    }
}
