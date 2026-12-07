import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Plus, Trash2, Printer, FileText, Search, ShoppingBag } from 'lucide-react';
import { Card } from '../components/ui/Card';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { Select } from '../components/ui/Select';
import { Textarea } from '../components/ui/Textarea';
import { StatusLabel } from '../components/ui/StatusLabel';
import { DataTable, TableColumn } from '../components/ui/DataTable';
import { Modal } from '../components/ui/Modal';
import { salesService } from '../services/salesService';
import { customerService } from '../services/customerService';
import { branchService } from '../services/branchService';
import { productService } from '../services/productService';
import {
  Branch,
  Customer,
  PaymentMethod,
  PaymentStatus,
  Product,
  SaleOrder,
} from '../types';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { usePagination } from '../hooks/usePagination';
import { useDebounce } from '../hooks/useDebounce';
import { formatCurrency, formatDateTime } from '../utils/formatters';
import { getErrorMessage } from '../utils/errorUtils';
import { useDocumentTitle } from '../hooks/useDocumentTitle';

interface OrderLineDraft {
  productId: number;
  productName: string;
  productSku: string;
  quantity: number;
  unitPrice: number;
  discount: number;
}

export const SalesPage: React.FC = () => {
  useDocumentTitle('Sales & Billing');
  const { user } = useAuth();
  const { showToast } = useToast();

  const [activeTab, setActiveTab] = useState<'new' | 'history'>('new');
  const [orders, setOrders] = useState<SaleOrder[]>([]);
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [branches, setBranches] = useState<Branch[]>([]);
  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(true);

  const [historySearch, setHistorySearch] = useState('');
  const debouncedHistorySearch = useDebounce(historySearch, 300);

  const [customerId, setCustomerId] = useState<string>('');
  const [branchId, setBranchId] = useState<string>(
    user?.branchId ? String(user.branchId) : ''
  );
  const [selectedProductId, setSelectedProductId] = useState<string>('');
  const [lines, setLines] = useState<OrderLineDraft[]>([]);
  const [orderDiscount, setOrderDiscount] = useState<number>(0);
  const [taxRatePercent, setTaxRatePercent] = useState<number>(8);
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('CARD');
  const [paymentStatus, setPaymentStatus] = useState<PaymentStatus>('PAID');
  const [paymentReference, setPaymentReference] = useState('');
  const [notes, setNotes] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const [invoiceOrder, setInvoiceOrder] = useState<SaleOrder | null>(null);

  const loadInitialData = useCallback(async () => {
    setLoading(true);
    try {
      const [salesData, custData, branchData, prodData] = await Promise.all([
        salesService.getAll({ search: debouncedHistorySearch }),
        customerService.getAll(),
        branchService.getAll(),
        productService.getAll(),
      ]);
      setOrders(salesData);
      setCustomers(custData);
      setBranches(branchData);
      const activeProds = prodData.filter((p) => p.active);
      setProducts(activeProds);

      setBranchId((prev) => prev || (branchData[0] ? String(branchData[0].id) : ''));
      setCustomerId((prev) => prev || (custData[0] ? String(custData[0].id) : ''));
      setSelectedProductId(
        (prev) => prev || (activeProds[0] ? String(activeProds[0].id) : '')
      );
    } catch (err) {
      showToast('error', 'Failed to load sales data', getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [debouncedHistorySearch, showToast]);

  useEffect(() => {
    void loadInitialData();
  }, [loadInitialData]);

  const pagination = usePagination(orders, 8);

  const addProductLine = () => {
    const product = products.find((p) => p.id === Number(selectedProductId));
    if (!product) return;

    setLines((prev) => {
      const existingIdx = prev.findIndex((l) => l.productId === product.id);
      if (existingIdx !== -1) {
        return prev.map((l, idx) =>
          idx === existingIdx ? { ...l, quantity: l.quantity + 1 } : l
        );
      }
      return [
        ...prev,
        {
          productId: product.id,
          productName: product.name,
          productSku: product.sku,
          quantity: 1,
          unitPrice: product.unitPrice,
          discount: 0,
        },
      ];
    });
  };

  const updateLine = (
    productId: number,
    field: 'quantity' | 'unitPrice' | 'discount',
    value: number
  ) => {
    setLines((prev) =>
      prev.map((l) =>
        l.productId === productId
          ? { ...l, [field]: Math.max(field === 'quantity' ? 1 : 0, value) }
          : l
      )
    );
  };

  const removeLine = (productId: number) => {
    setLines((prev) => prev.filter((l) => l.productId !== productId));
  };

  const totals = useMemo(() => {
    const subtotal = lines.reduce(
      (sum, l) => sum + Math.max(0, l.quantity * l.unitPrice - l.discount),
      0
    );
    const taxable = Math.max(0, subtotal - orderDiscount);
    const taxAmount = Number(((taxable * taxRatePercent) / 100).toFixed(2));
    const grandTotal = Number((taxable + taxAmount).toFixed(2));
    return { subtotal, taxAmount, grandTotal };
  }, [lines, orderDiscount, taxRatePercent]);

  const handleCreateOrder = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!customerId || !branchId) {
      showToast('warning', 'Missing Info', 'Select both a customer and a branch.');
      return;
    }
    if (lines.length === 0) {
      showToast('warning', 'Empty Order', 'Add at least one furniture item to the order.');
      return;
    }

    setSubmitting(true);
    try {
      const created = await salesService.create({
        customerId: Number(customerId),
        branchId: Number(branchId),
        items: lines.map((l) => ({
          productId: l.productId,
          quantity: l.quantity,
          unitPrice: l.unitPrice,
          discount: l.discount,
        })),
        discountAmount: orderDiscount,
        taxRatePercent,
        paymentMethod,
        paymentStatus,
        paymentReference: paymentReference.trim() || undefined,
        notes: notes.trim() || undefined,
      });

      showToast(
        'success',
        'Order Created',
        `Invoice ${created.invoiceNumber} generated.`
      );
      setLines([]);
      setOrderDiscount(0);
      setPaymentReference('');
      setNotes('');
      setInvoiceOrder(created);
      await loadInitialData();
    } catch (err) {
      showToast('error', 'Order Failed', getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const historyColumns: TableColumn<SaleOrder>[] = [
    {
      key: 'invoice',
      header: 'Invoice #',
      render: (s) => (
        <span className="font-mono text-xs font-semibold">{s.invoiceNumber}</span>
      ),
    },
    {
      key: 'customer',
      header: 'Customer',
      render: (s) => (
        <div>
          <p className="font-medium text-slate-900">{s.customerName}</p>
          <p className="text-xs text-slate-500">{s.branchName}</p>
        </div>
      ),
    },
    {
      key: 'date',
      header: 'Date',
      render: (s) => <span className="text-xs">{formatDateTime(s.createdAt)}</span>,
    },
    { key: 'method', header: 'Payment', render: (s) => s.paymentMethod },
    {
      key: 'status',
      header: 'Status',
      render: (s) => (
        <StatusLabel variant={s.paymentStatus === 'PAID' ? 'success' : 'warning'}>
          {s.paymentStatus}
        </StatusLabel>
      ),
    },
    {
      key: 'total',
      header: 'Total',
      align: 'right',
      render: (s) => (
        <span className="font-semibold text-slate-900">
          {formatCurrency(s.totalAmount)}
        </span>
      ),
    },
    {
      key: 'actions',
      header: 'Invoice',
      align: 'right',
      render: (s) => (
        <Button
          size="sm"
          variant="outline"
          leftIcon={<FileText className="h-3.5 w-3.5" />}
          onClick={() => setInvoiceOrder(s)}
        >
          Preview
        </Button>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Sales &amp; Billing</h1>
        <p className="mt-0.5 text-sm text-slate-500">
          Create customer sales orders, calculate taxes &amp; discounts, and preview invoices.
        </p>
      </div>

      <div className="flex gap-2 border-b border-slate-200">
        <button
          type="button"
          onClick={() => setActiveTab('new')}
          className={`inline-flex items-center gap-1.5 whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-medium ${
            activeTab === 'new'
              ? 'border-navy-900 text-navy-900'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          <ShoppingBag className="h-4 w-4" />
          New Sales Order
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('history')}
          className={`whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-medium ${
            activeTab === 'history'
              ? 'border-navy-900 text-navy-900'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          Sales History ({orders.length})
        </button>
      </div>

      {activeTab === 'new' ? (
        <form onSubmit={handleCreateOrder} className="grid grid-cols-1 gap-6 lg:grid-cols-3">
          <div className="space-y-6 lg:col-span-2">
            <Card title="Order Context & Line Items">
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <Select
                  label="Customer"
                  value={customerId}
                  onChange={(e) => setCustomerId(e.target.value)}
                  options={customers.map((c) => ({
                    label: `${c.fullName} (${c.phone})`,
                    value: c.id,
                  }))}
                  required
                />
                <Select
                  label="Selling Branch"
                  value={branchId}
                  onChange={(e) => setBranchId(e.target.value)}
                  options={branches.map((b) => ({ label: b.name, value: b.id }))}
                  required
                />
              </div>

              <div className="mt-5 flex flex-wrap items-end gap-3 border-t border-slate-100 pt-5">
                <div className="min-w-[240px] flex-1">
                  <Select
                    label="Add Furniture Product"
                    value={selectedProductId}
                    onChange={(e) => setSelectedProductId(e.target.value)}
                    options={products.map((p) => ({
                      label: `${p.name} — ${formatCurrency(p.unitPrice)}`,
                      value: p.id,
                    }))}
                  />
                </div>
                <Button
                  type="button"
                  variant="secondary"
                  leftIcon={<Plus className="h-4 w-4" />}
                  onClick={addProductLine}
                >
                  Add Item
                </Button>
              </div>

              {lines.length === 0 ? (
                <div className="mt-6 rounded-lg border border-dashed border-slate-300 py-10 text-center text-sm text-slate-500">
                  No furniture items added yet. Select a product above and click &ldquo;Add Item&rdquo;.
                </div>
              ) : (
                <div className="mt-5 overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-slate-200 text-xs font-semibold text-slate-600">
                        <th className="py-2 pr-3">Product</th>
                        <th className="w-20 py-2 px-2">Qty</th>
                        <th className="w-28 py-2 px-2">Unit Price</th>
                        <th className="w-24 py-2 px-2">Discount</th>
                        <th className="py-2 pl-2 text-right">Line Total</th>
                        <th className="w-10 py-2" />
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {lines.map((line) => {
                        const lineTotal = Math.max(
                          0,
                          line.quantity * line.unitPrice - line.discount
                        );
                        return (
                          <tr key={line.productId}>
                            <td className="py-3 pr-3">
                              <p className="font-medium text-slate-900">{line.productName}</p>
                              <p className="font-mono text-xs text-slate-500">
                                {line.productSku}
                              </p>
                            </td>
                            <td className="py-3 px-2">
                              <input
                                type="number"
                                min={1}
                                value={line.quantity}
                                onChange={(e) =>
                                  updateLine(
                                    line.productId,
                                    'quantity',
                                    Number(e.target.value)
                                  )
                                }
                                className="tabular-nums w-full rounded border border-slate-300 px-2 py-1 text-sm"
                              />
                            </td>
                            <td className="py-3 px-2">
                              <input
                                type="number"
                                min={0}
                                step="0.01"
                                value={line.unitPrice}
                                onChange={(e) =>
                                  updateLine(
                                    line.productId,
                                    'unitPrice',
                                    Number(e.target.value)
                                  )
                                }
                                className="tabular-nums w-full rounded border border-slate-300 px-2 py-1 text-sm"
                              />
                            </td>
                            <td className="py-3 px-2">
                              <input
                                type="number"
                                min={0}
                                step="0.01"
                                value={line.discount}
                                onChange={(e) =>
                                  updateLine(
                                    line.productId,
                                    'discount',
                                    Number(e.target.value)
                                  )
                                }
                                className="tabular-nums w-full rounded border border-slate-300 px-2 py-1 text-sm"
                              />
                            </td>
                            <td className="tabular-nums py-3 pl-2 text-right font-semibold text-slate-900">
                              {formatCurrency(lineTotal)}
                            </td>
                            <td className="py-3 text-right">
                              <button
                                type="button"
                                onClick={() => removeLine(line.productId)}
                                className="rounded p-1 text-slate-400 hover:bg-red-50 hover:text-red-600"
                                aria-label="Remove item"
                              >
                                <Trash2 className="h-4 w-4" />
                              </button>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </Card>
          </div>

          <div className="space-y-6">
            <Card title="Billing & Payment Summary">
              <div className="space-y-4">
                <div className="grid grid-cols-2 gap-3">
                  <Input
                    label="Order Discount ($)"
                    type="number"
                    min="0"
                    step="0.01"
                    value={orderDiscount}
                    onChange={(e) => setOrderDiscount(Math.max(0, Number(e.target.value)))}
                  />
                  <Input
                    label="Tax Rate (%)"
                    type="number"
                    min="0"
                    step="0.1"
                    value={taxRatePercent}
                    onChange={(e) => setTaxRatePercent(Math.max(0, Number(e.target.value)))}
                  />
                </div>

                <Select
                  label="Payment Method"
                  value={paymentMethod}
                  onChange={(e) => setPaymentMethod(e.target.value as PaymentMethod)}
                  options={[
                    { label: 'Credit / Debit Card', value: 'CARD' },
                    { label: 'Cash', value: 'CASH' },
                    { label: 'Bank Transfer', value: 'BANK_TRANSFER' },
                    { label: 'Mobile Payment', value: 'MOBILE_PAYMENT' },
                  ]}
                />

                <Select
                  label="Payment Status"
                  value={paymentStatus}
                  onChange={(e) => setPaymentStatus(e.target.value as PaymentStatus)}
                  options={[
                    { label: 'Paid', value: 'PAID' },
                    { label: 'Partial', value: 'PARTIAL' },
                    { label: 'Pending', value: 'PENDING' },
                  ]}
                />

                <Input
                  label="Payment Reference"
                  value={paymentReference}
                  onChange={(e) => setPaymentReference(e.target.value)}
                  placeholder="Optional card auth / wire ref"
                />

                <Textarea
                  label="Delivery / Order Notes"
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder="Delivery schedule or special handling..."
                />

                <div className="tabular-nums space-y-2 border-t border-slate-200 pt-4 text-sm">
                  <div className="flex justify-between text-slate-600">
                    <span>Subtotal</span>
                    <span>{formatCurrency(totals.subtotal)}</span>
                  </div>
                  <div className="flex justify-between text-slate-600">
                    <span>Order Discount</span>
                    <span>-{formatCurrency(orderDiscount)}</span>
                  </div>
                  <div className="flex justify-between text-slate-600">
                    <span>Tax ({taxRatePercent}%)</span>
                    <span>{formatCurrency(totals.taxAmount)}</span>
                  </div>
                  <div className="flex justify-between border-t border-slate-200 pt-2 text-base font-bold text-slate-900">
                    <span>Grand Total</span>
                    <span>{formatCurrency(totals.grandTotal)}</span>
                  </div>
                </div>

                <Button type="submit" isLoading={submitting} className="w-full">
                  Complete Sale &amp; Generate Invoice
                </Button>
              </div>
            </Card>
          </div>
        </form>
      ) : (
        <Card noPadding>
          <div className="border-b border-slate-100 p-4">
            <div className="relative max-w-sm">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={historySearch}
                onChange={(e) => {
                  setHistorySearch(e.target.value);
                  pagination.resetPage();
                }}
                placeholder="Search invoice # or customer..."
                className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-navy-900 focus:outline-none focus:ring-2 focus:ring-slate-200"
              />
            </div>
          </div>
          <DataTable
            columns={historyColumns}
            data={pagination.paginatedItems}
            keyExtractor={(s) => s.id}
            isLoading={loading}
            emptyTitle="No sales orders found"
            pagination={{
              currentPage: pagination.currentPage,
              totalPages: pagination.totalPages,
              totalItems: pagination.totalItems,
              pageSize: pagination.pageSize,
              onPageChange: pagination.goToPage,
            }}
          />
        </Card>
      )}

      <Modal
        isOpen={Boolean(invoiceOrder)}
        onClose={() => setInvoiceOrder(null)}
        title={`Invoice ${invoiceOrder?.invoiceNumber || ''}`}
        maxWidth="xl"
      >
        {invoiceOrder && (
          <div className="space-y-5">
            <div className="flex flex-wrap justify-between gap-4 border-b border-slate-200 pb-4">
              <div>
                <h4 className="text-lg font-bold text-slate-900">OakCraft Furniture</h4>
                <p className="text-xs text-slate-500">{invoiceOrder.branchName}</p>
              </div>
              <div className="text-right text-xs text-slate-600">
                <p className="font-mono text-sm font-bold text-slate-900">
                  {invoiceOrder.invoiceNumber}
                </p>
                <p className="tabular-nums">{formatDateTime(invoiceOrder.createdAt)}</p>
                <p>Processed by: {invoiceOrder.createdBy}</p>
              </div>
            </div>

            <div className="grid grid-cols-2 gap-4 text-sm">
              <div>
                <p className="text-xs font-semibold text-slate-500">Billed To</p>
                <p className="font-semibold text-slate-900">{invoiceOrder.customerName}</p>
                {invoiceOrder.customerPhone && (
                  <p className="text-xs text-slate-500">{invoiceOrder.customerPhone}</p>
                )}
              </div>
              <div className="text-right">
                <p className="text-xs font-semibold text-slate-500">Payment</p>
                <p className="font-medium text-slate-900">
                  {invoiceOrder.paymentMethod} ({invoiceOrder.paymentStatus})
                </p>
                {invoiceOrder.paymentReference && (
                  <p className="text-xs text-slate-500">
                    Ref: {invoiceOrder.paymentReference}
                  </p>
                )}
              </div>
            </div>

            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs font-semibold text-slate-600">
                  <th className="px-3 py-2">Item</th>
                  <th className="px-3 py-2 text-right">Qty</th>
                  <th className="px-3 py-2 text-right">Unit Price</th>
                  <th className="px-3 py-2 text-right">Discount</th>
                  <th className="px-3 py-2 text-right">Line Total</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {invoiceOrder.items.map((item, i) => (
                  <tr key={i}>
                    <td className="px-3 py-2.5">
                      <p className="font-medium text-slate-900">{item.productName}</p>
                      <p className="font-mono text-xs text-slate-500">{item.productSku}</p>
                    </td>
                    <td className="tabular-nums px-3 py-2.5 text-right">{item.quantity}</td>
                    <td className="tabular-nums px-3 py-2.5 text-right">
                      {formatCurrency(item.unitPrice)}
                    </td>
                    <td className="tabular-nums px-3 py-2.5 text-right">
                      {formatCurrency(item.discount)}
                    </td>
                    <td className="tabular-nums px-3 py-2.5 text-right font-semibold">
                      {formatCurrency(item.lineTotal)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

            <div className="tabular-nums ml-auto max-w-xs space-y-1.5 border-t border-slate-200 pt-3 text-sm">
              <div className="flex justify-between text-slate-600">
                <span>Subtotal</span>
                <span>{formatCurrency(invoiceOrder.subtotal)}</span>
              </div>
              <div className="flex justify-between text-slate-600">
                <span>Discount</span>
                <span>-{formatCurrency(invoiceOrder.discountAmount)}</span>
              </div>
              <div className="flex justify-between text-slate-600">
                <span>Tax</span>
                <span>{formatCurrency(invoiceOrder.taxAmount)}</span>
              </div>
              <div className="flex justify-between border-t border-slate-200 pt-2 text-base font-bold text-slate-900">
                <span>Total</span>
                <span>{formatCurrency(invoiceOrder.totalAmount)}</span>
              </div>
            </div>

            {invoiceOrder.notes && (
              <p className="rounded bg-slate-50 p-3 text-xs text-slate-600">
                <strong>Notes:</strong> {invoiceOrder.notes}
              </p>
            )}

            <div className="no-print flex justify-end gap-2 pt-2">
              <Button
                variant="outline"
                leftIcon={<Printer className="h-4 w-4" />}
                onClick={() => window.print()}
              >
                Print Invoice
              </Button>
              <Button onClick={() => setInvoiceOrder(null)}>Close</Button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
};
