export interface AuthResponse {
  token: string;
  tokenType: string;
  id: number;
  name: string;
  email: string;
  role: 'CUSTOMER' | 'ADMIN';
}

export interface Product {
  id: number;
  name: string;
  description?: string;
  price: number;
  discount?: number;
  stock?: number;
  brand?: string;
  color?: string;
  size?: string;
  imageUrl?: string | null;
  categoryId?: number;
  categoryName?: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  totalPages: number;
  totalItems: number;
}

export interface ApiError {
  status: number;
  error: string;
  message: string;
  path?: string;
  details?: string[];
}

export interface Review {
  id: number;
  productId: number;
  userId: number;
  userName: string;
  rating: number;
  title: string;
  comment?: string | null;
  createdAt: string;
}

export interface ProductReviewsResponse {
  items: Review[];
  page: number;
  totalPages: number;
  totalItems: number;
  averageRating: number;
  reviewCount: number;
}

export interface CartItem {
  productId: number;
  productName: string;
  price: number;
  discount: number;
  quantity: number;
  lineTotal: number;
}

export interface CartResponse {
  items: CartItem[];
  itemCount: number;
  cartTotal: number;
}

export interface CouponPreviewResponse {
  code: string;
  subtotal: number;
  discountAmount: number;
  totalAfterDiscount: number;
  valid: boolean;
  message: string;
}

export interface OrderItemResponse {
  productId: number;
  productName: string;
  unitPrice: number;
  discount: number;
  quantity: number;
  lineTotal: number;
}

export interface OrderResponse {
  id: number;
  status: string;
  subtotalAmount?: number;
  discountAmount?: number;
  couponCode?: string | null;
  totalAmount: number;
  shippingAddress: string;
  paymentMethod: string;
  paymentStatus?: string | null;
  createdAt: string;
  items: OrderItemResponse[];
}

export interface OrderStatusHistoryItem {
  fromStatus: string | null;
  toStatus: string;
  changedAt: string;
  note?: string | null;
}

export interface OrderTrackingResponse {
  orderId: number;
  currentStatus: string;
  history: OrderStatusHistoryItem[];
}

export interface AnalyticsSummaryResponse {
  totalOrders: number;
  totalRevenue: number;
  totalCustomers: number;
  totalProducts: number;
}

export interface OrderStatusSummaryResponse {
  placed: number;
  confirmed: number;
  shipped: number;
  delivered: number;
  cancelled: number;
}

export interface TopProductResponse {
  productId: number;
  productName: string;
  quantitySold: number;
  revenue: number;
}
