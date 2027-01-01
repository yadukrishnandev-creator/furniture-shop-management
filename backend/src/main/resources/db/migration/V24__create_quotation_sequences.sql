ALTER TABLE quotation_sequences
DROP CHECK chk_quotation_sequence_number,
    DROP FOREIGN KEY fk_quotation_sequence_branch,
    DROP PRIMARY KEY;

ALTER TABLE quotation_sequences
    CHANGE COLUMN sequence_year quotation_year INT NOT NULL,
    CHANGE COLUMN next_number last_number BIGINT NOT NULL DEFAULT 0;

ALTER TABLE quotation_sequences
    ADD PRIMARY KEY (branch_id, quotation_year),
    ADD CONSTRAINT fk_quotation_sequences_branch
        FOREIGN KEY (branch_id) REFERENCES branches(id),
    ADD CONSTRAINT chk_quotation_sequences_year
        CHECK (quotation_year >= 2000),
    ADD CONSTRAINT chk_quotation_sequences_number
        CHECK (last_number >= 0);