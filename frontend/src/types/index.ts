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
  createdAt?: string;
}

export type ProductPayload = Omit<Product, 'id' | 'totalStock' | 'createdAt'>;

export interface Material {
  id: number;
  name: string;
  brand: string;
  specification: string;
  unit: string;
  price: number;
  stock: number;
  branchId: number;
  branchName: string;
  version: number;
}

export interface CreateMaterialPayload {
  name: string;
  brand: string;
  specification: string;
  unit: string;
  price: number;
  stock: number;
  branchId: number;
}

export interface UpdateMaterialPayload extends CreateMaterialPayload {
  version: number;
}

export interface InventoryItem {
  id: number;
  productId: number;
  productSku: string;
  productName: string;
  category: string;
  branchId: number;
  branchName: string;
  quantity: number;
  reorderLevel: number;
  unitPrice: number;
  updatedAt: string;
}

export type InventoryTransactionType = 'RESTOCK' | 'SALE' | 'ADJUSTMENT' | 'RETURN';

export interface InventoryTransaction {
  id: number;
  productId: number;
  productSku: string;
  productName: string;
  branchId: number;
  branchName: string;
  type: InventoryTransactionType;
  quantityChange: number;
  previousQuantity: number;
  newQuantity: number;
  reason: string;
  performedBy: string;
  createdAt: string;
}

export interface StockAdjustmentPayload {
  branchId: number;
  productId: number;
  type: 'RESTOCK' | 'ADJUSTMENT' | 'RETURN';
  quantityChange: number;
  reason: string;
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
  lowStockItems: InventoryItem[];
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
