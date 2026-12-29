# Sales Service Invariants

These rules are service-level guarantees layered on the Sales entity
foundation. Order confirmation and invoice issuance are implemented in Stage 2;
payment and fulfilment guarantees remain future service responsibilities.

- **Payment overpayment:** Lock the sales order in the payment transaction,
  calculate the balance from persisted order totals and all persisted payments,
  and reject any payment that exceeds the remaining balance. The uniqueness
  constraint on a payment idempotency key must be resolved before attempting a
  new payment.
- **Cumulative fulfilment quantity:** Lock the order and its lines, sum or use
  transactionally maintained fulfilled quantities, and reject fulfilment that
  would exceed `quantity_ordered`. Persist fulfilment rows and update line
  quantities in the same transaction as InventoryService stock-out operations.
- **Idempotency hash comparison:** Scope keys to the order. If the key already
  exists, compare the stored canonical request hash with the retry hash; return
  the original result only for an exact match and report a conflict otherwise.
- **Atomic invoice number allocation (implemented in Stage 2):** In one
  confirmation transaction, ensure the `(branch_id, fiscal_period)` sequence row exists with an
  `INSERT ... ON DUPLICATE KEY UPDATE` no-op, then load that exact row using
  `SalesInvoiceSequenceRepository.findByIdForUpdate`. Increment and persist
  the locked counter, then insert the invoice and invoice items before
  committing. The sequence-row creation upsert serializes concurrent first
  requests on the composite primary key; after it completes, the pessimistic
  row lock serializes number allocation. Keep sequence update and invoice
  insertion in the same transaction. Stage 2 derives the `YYYY-YY` period
  from an April-through-March financial year and formats numbers as
  `INV-{branch-code}-{period}-{six-digit-sequence}`; values longer than six
  sequence digits are not truncated.
- **Invoice snapshot consistency (implemented in Stage 2):** Create invoice
  items only from the confirmed `SalesOrderItem` snapshot values. Copy all product snapshot fields,
  including `product_image_url_snapshot`, as well as quantities, prices,
  discounts, GST code/rate, tax and line totals. Do not rebuild invoice
  descriptions or images from the current Product catalogue. The database
  makes issued invoice rows immutable, but it does not enforce equality between
  invoice-item snapshots and order-item snapshots; the invoice service must
  validate this before issue.
- **Consistent financial calculations (implemented for confirmation in Stage 2):**
  Calculate line gross, discounts, taxable amount, GST, line totals, and order/invoice totals with `BigDecimal`
  and one documented INR rounding policy. Recompute from persisted order lines
  and GST snapshots; do not accept client totals. Validate that fixed and
  percentage discount amounts match the selected discount type, discounts do
  not exceed gross, invoice header totals match the confirmed order totals,
  and invoice-item arithmetic and snapshots match their source order lines.
  Database checks enforce per-line arithmetic, discount bounds, and header
  grand-total arithmetic, but do not compute discount formulas or aggregate
  child rows into header totals. These remain service responsibilities unless
  a future database design provides a safe, maintainable cross-row guarantee.

- **GST classification limitation:** Stage 1 accepts the GST code from the
  order-item request, resolves it against exactly one active GST configuration
  effective today, and stores the configuration reference and rate snapshot.
  Stage 2 revalidates that reference and rate against the active configuration
  when confirming and preserves those values in the invoice. The product model
  has no GST classification; a future product-tax design must supply and
  validate the product's GST classification rather than trusting a caller to
  select a code.

- **GST write boundary and overlap integrity:** V20 is installed in the
  connected database and removed the `gst_configuration_active_ranges` mirror,
  but its source file is missing from this worktree. V20's overlap triggers
  attempt locking reads against `gst_configurations` from that table's own
  insert/update triggers; MySQL rejects those writes with error 1442. V21
  removes those broken overlap triggers and installs
  `sp_gst_configuration_create`, `sp_gst_configuration_update`,
  `sp_gst_configuration_set_active`, and `sp_gst_configuration_delete`.
  Configuration rows are the sole range source of truth; there is no helper
  table to desynchronize or alter directly.
- **GST lock ordering and transaction boundary:** Each procedure first ensures
  the `gst_configuration_code_locks` row exists with
  `INSERT ... ON DUPLICATE KEY UPDATE` on its primary key, then locks that
  exact row with `SELECT ... FOR UPDATE`, then reads/locks relevant GST
  configuration rows and writes the configuration. A duplicate-key no-op
  update acquires the exclusive row lock directly; `INSERT IGNORE` followed by
  a lock upgrade deadlocked under concurrent first use. V22 permits only this
  unchanged-key update while continuing to reject actual code-key changes.
  Overlap checks use half-open ranges
  `[effective_from, effective_to)` with a null end treated as open-ended.
  Update/activation checks exclude their own configuration ID; GST code changes
  are not supported. The lock row, check and configuration write are one InnoDB
  transaction. Procedures are transaction-neutral: they never begin, commit
  or roll back. Spring must invoke every procedure inside an active transaction
  (`@Transactional`), so the per-code lock cannot be released between the
  lock, overlap check and configuration write.
- **GST database permissions:** The intended runtime identity must have
  `EXECUTE` on the four GST procedures and the reads required by the
  application, but must not have direct `INSERT`, `UPDATE` or `DELETE` on
  either `gst_configurations` or `gst_configuration_code_locks`. The intended
  dedicated procedure definer needs only the table reads and writes used by
  those routines. The Flyway identity needs schema migration DDL/DML privileges
  and temporary authority to create routines/triggers with the dedicated
  definer. These must be three separate database accounts; no account or
  password is provisioned by migration SQL. `application.properties` now
  takes runtime credentials from `DB_USERNAME`/`DB_PASSWORD` and Flyway
  credentials from `FLYWAY_DB_USERNAME`/`FLYWAY_DB_PASSWORD`; the Flyway URL
  may be set separately with `FLYWAY_DB_URL`.
- **GST permission verification status:** The connected database currently
  has only the administrative `root@localhost` account (apart from MySQL
  system accounts). All four procedures and both lock-table protection
  triggers are currently defined by `root@localhost`. The root account has
  global privileges and is still the configured identity used in the existing
  development environment; therefore the restricted runtime boundary,
  limited procedure definer, and separated Flyway identity are **not yet
  enforced or verified**. A follow-up migration must recreate the routines and
  protection triggers with the dedicated definer; V21/V22 must remain
  immutable. Account provisioning and grants require explicit database
  administration and must be tested using the resulting restricted runtime
  account before any security claim is made.
- **GST Spring integration and verification status:** Invoke procedures using
  a Spring-managed JDBC connection (`JdbcTemplate`/`CallableStatement`) inside
  the service transaction; translate `SIGNAL SQLSTATE '45000'` into a
  validation/conflict response and let the transaction roll back. The
  connected development datasource currently uses `root` with a blank
  password. Procedure behavior is tested through database calls, but runtime
  least-privilege enforcement and a limited procedure definer have **not** been
  verified; they require deployment configuration and a restricted-account
  integration test. The missing V20 source is ignored by Flyway's default
  `*:future` validation pattern only while V20 is newer than all locally
  resolved migrations. After V21 was added, Flyway classified V20 as an
  applied-but-missing migration. Validation in the connected development
  database therefore requires the explicit
  `SPRING_FLYWAY_IGNORE_MIGRATION_PATTERNS=versioned:missing,*:future` override.
  This override ignores all missing versioned migrations and must not be
  enabled casually in production. Recover the exact V20 source/checksum from
  the deployment artifact for reproducible history and normal validation.

`product_image_url_snapshot` is included in both order and invoice lines as
historical catalogue metadata. It preserves the URL at the time of the order,
not the image bytes; a mutable or unavailable URL cannot guarantee that the
same image remains viewable indefinitely.
