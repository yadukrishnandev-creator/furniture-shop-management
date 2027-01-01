
package com.furnitureshop.quotation;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "quotation_sequences")
public class QuotationSequence {

    @EmbeddedId
    private QuotationSequenceId id;

    @Column(name = "last_number", nullable = false)
    private Long lastNumber = 0L;

    protected QuotationSequence() {
    }

    public QuotationSequence(QuotationSequenceId id) {
        this.id = id;
        this.lastNumber = 0L;
    }

    public long allocateNext() {
        if (lastNumber == Long.MAX_VALUE) {
            throw new IllegalStateException(
                    "Quotation sequence has reached its maximum value"
            );
        }

        lastNumber++;
        return lastNumber;
    }

    public QuotationSequenceId getId() {
        return id;
    }

    public Long getLastNumber() {
        return lastNumber;
    }
}
