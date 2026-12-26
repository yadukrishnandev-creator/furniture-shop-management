export type UserRole = 'ADMIN' | 'BRANCH_MANAGER' | 'STAFF';

export interface AuthUser {
  id: number;
  username: string;
  fullName: string;
  email: string;
  role: UserRole;
  branchId: number | null;
  branchName?: string | null;
  active: boolean;
}

export interface LoginCredentials {
  username: string;
  password: string;
}

export interface ApiError {
  status: number;
  message: string;
  fieldErrors?: Record<string, string>;
  timestamp?: string;
  path?: string;
}

export interface Branch {
  id: number;
  code: string;
  name: string;
  address: string;
  city: string;
  phone: string;
  email: string;
  managerName?: string;
  active: boolean;
  createdAt?: string;
}

export type BranchPayload = Omit<Branch, 'id' | 'createdAt'>;

export interface UserRecord {
  id: number;
  username: string;
  fullName: string;
  email: string;
  phone?: string;
  role: UserRole;
  branchId: number | null;
  branchName?: string | null;
  active: boolean;
  createdAt?: string;
}

export interface CreateUserPayload {
  username: string;
  password: string;
  fullName: string;
  email: string;
  phone?: string;
  role: UserRole;
  branchId: number | null;
  active: boolean;
}

export interface UpdateUserPayload {
  fullName: string;
  email: string;
  phone?: string;
  role: UserRole;
  branchId: number | null;
  active: boolean;
}

export type ProductCategory =
  | 'LIVING_ROOM'
  | 'BEDROOM'
  | 'DINING'
  | 'OFFICE'
  | 'OUTDOOR'
  | 'STORAGE'
  | 'DECOR';

export interface Product {
  id: number;
  sku: string;
  name: string;
  category: ProductCategory | string;
  description: string;
  unitPrice: number;
  costPrice?: number;
  imageUrl?: string;
  material?: string;
  dimensions?: string;
  active: boolean;
  totalStock?: number;
  branchId?: number | null;
  branchQuantity?: number | null;
  createdAt?: string;
  updatedAt?: string;
  createdBy?: string;
  updatedBy?: string;
  version?: number;
}

export type ProductPayload = Omit<
  Product,
  | 'id'
  | 'totalStock'
  | 'branchId'
  | 'branchQuantity'
  | 'createdAt'
  | 'updatedAt'
  | 'createdBy'
  | 'updatedBy'
  | 'version'
>;

export interface ProductBranchAssignment {
  branchId: number;
  productId: number;
  quantity: number;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export type ProductInventoryTransactionType =
  | 'STOCK_IN'
  | 'STOCK_OUT'
  | 'ADJUSTMENT';

export type ProductInventoryReferenceType =
  | 'PURCHASE_RECEIPT'
  | 'SALE'
  | 'MANUAL_RECEIPT'
  | 'MANUAL_ISSUE'
  | 'MANUAL_ADJUSTMENT'
  | 'TRANSFER'
  | 'CUSTOMER_RETURN';

export interface ProductStock {
  branchId: number;
  branchCode: string;
  branchName: string;
  productId: number;
  sku: string;
  name: string;
  category: ProductCategory;
  quantity: number;
  active: boolean;
}

export interface ProductInventoryMovement {
  id: number;
  branchId: number;
  productId: number;
  productName: string;
  transactionType: ProductInventoryTransactionType;
  quantity: number;
  previousStock: number;
  newStock: number;
  referenceType: ProductInventoryReferenceType | null;
  referenceId: number | null;
  reason: string | null;
  createdBy: string | null;
  createdAt: string | null;
}

export interface ProductInventoryFilters {
  branchId: number;
  productId?: number;
  transactionType?: ProductInventoryTransactionType;
  fromDate?: string;
  toDate?: string;
  page?: number;
  size?: number;
}

export interface ProductStockInPayload {
  branchId: number;
  productId: number;
  quantity: number;
  referenceType: 'MANUAL_RECEIPT';
  referenceId: number;
}

export interface ProductStockOutPayload {
  branchId: number;
  productId: number;
  quantity: number;
  referenceType: 'MANUAL_ISSUE';
  referenceId: number;
}

export interface ProductStockAdjustmentPayload {
  branchId: number;
  productId: number;
  quantityChange: number;
  reason: string;
}

export interface InventoryItem {
  materialId: number;
  name: string;
  brand: string;
  specification: string;
  unit: string;
  stock: number;
  reorderLevel: number;
  branchId: number;
  branchCode: string;
  branchName: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
}

export type InventoryTransactionType =
  | 'STOCK_IN'
  | 'STOCK_OUT'
  | 'RECEIPT'
  | 'ADJUSTMENT'
  | 'SALE'
  | 'RETURN'
  | 'OPENING_BALANCE'
  | 'TRANSFER_IN'
  | 'TRANSFER_OUT';

export interface InventoryTransaction {
  id: number;
  materialId: number;
  branchId: number;
  transactionType: InventoryTransactionType;
  quantity: number;
  previousStock: number;
  newStock: number;
  referenceType: string | null;
  referenceId: number | null;
  reason: string | null;
  createdAt: string | null;
}

export interface InventoryAdjustmentPayload {
  branchId: number;
  materialId: number;
  quantityChange: number;
  reason: string;
}

export interface MaterialIssuePayload {
  branchId: number;
  materialId: number;
  quantity: number;
}

export interface Customer {
  id: number;
  fullName: string;
  email: string;
  phone: string;
  address: string;
  city?: string;
  totalOrders?: number;
  totalSpent?: number;
  createdAt?: string;
}

export type CustomerPayload = Omit<Customer, 'id' | 'totalOrders' | 'totalSpent' | 'createdAt'>;

export type PaymentMethod = 'CASH' | 'CARD' | 'BANK_TRANSFER' | 'MOBILE_PAYMENT';

export type PaymentStatus = 'PAID' | 'PARTIAL' | 'PENDING';

export interface SaleOrderItem {
  id?: number;
  productId: number;
  productSku: string;
  productName: string;
  quantity: number;
  unitPrice: number;
  discount: number;
  lineTotal: number;
}

export interface SaleOrder {
  id: number;
  invoiceNumber: string;
  customerId: number;
  customerName: string;
  customerPhone?: string;
  branchId: number;
  branchName: string;
  items: SaleOrderItem[];
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  totalAmount: number;
  paymentMethod: PaymentMethod;
  paymentStatus: PaymentStatus;
  paymentReference?: string;
  notes?: string;
  createdBy: string;
  createdAt: string;
}

export interface CreateSaleOrderPayload {
  customerId: number;
  branchId: number;
  items: {
    productId: number;
    quantity: number;
    unitPrice: number;
    discount: number;
  }[];
  discountAmount: number;
  taxRatePercent: number;
  paymentMethod: PaymentMethod;
  paymentStatus: PaymentStatus;
  paymentReference?: string;
  notes?: string;
}

export interface MonthlySalesPoint {
  month: string;
  sales: number;
  orders: number;
}

export interface DashboardSummary {
  totalSales: number;
  salesGrowthPercent: number;
  totalProducts: number;
  totalBranches: number;
  activeBranches: number;
  totalCustomers: number;
  lowStockCount: number;
  monthlySales: MonthlySalesPoint[];
  recentTransactions: SaleOrder[];
  lowStockItems: DashboardLowStockItem[];
}

export interface DashboardLowStockItem {
  id: number;
  productId: number;
  productSku: string;
  productName: string;
  branchId: number;
  branchName: string;
  quantity: number;
  reorderLevel: number;
}

export interface DailySalesReportRow {
  date: string;
  orderCount: number;
  grossSales: number;
  discounts: number;
  netSales: number;
}

export interface BranchSalesReportRow {
  branchId: number;
  branchName: string;
  branchCode: string;
  orderCount: number;
  totalRevenue: number;
  averageOrderValue: number;
}

export interface InventoryReportRow {
  productId: number;
  sku: string;
  productName: string;
  category: string;
  branchName: string;
  quantity: number;
  reorderLevel: number;
  stockValue: number;
  status: 'IN_STOCK' | 'LOW_STOCK' | 'OUT_OF_STOCK';
}

export interface ReportFilterParams {
  startDate: string;
  endDate: string;
  branchId?: number | '';
}
