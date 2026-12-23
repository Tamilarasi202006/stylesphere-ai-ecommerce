import api from '../lib/api';
import type {
  AnalyticsSummaryResponse,
  OrderResponse,
  OrderStatusSummaryResponse,
  Product,
  TopProductResponse,
} from '../types';
import type { Category } from './categoryService';

export interface MonthlyRevenueItem {
  year: number;
  month: number;
  orderCount: number;
  revenue: number;
}

export interface TopCategoryItem {
  categoryId: number;
  categoryName: string;
  quantitySold: number;
  revenue: number;
}

export interface AdminUserItem {
  id: number;
  name: string;
  email: string;
  role: 'CUSTOMER' | 'ADMIN';
}

export interface ProductPayload {
  name: string;
  description?: string;
  price: number;
  discount: number;
  stock: number;
  brand: string;
  color?: string;
  size?: string;
  imageUrl?: string;
  categoryId: number;
}

export const adminService = {
  async getSummary(): Promise<AnalyticsSummaryResponse> {
    const res = await api.get<AnalyticsSummaryResponse>('/admin/analytics/summary');
    return res.data;
  },

  async getMonthlyRevenue(): Promise<MonthlyRevenueItem[]> {
    const res = await api.get<MonthlyRevenueItem[]>('/admin/analytics/revenue/monthly');
    return res.data;
  },

  async getTopProducts(limit = 10): Promise<TopProductResponse[]> {
    const res = await api.get<TopProductResponse[]>('/admin/analytics/products/top', {
      params: { limit },
    });
    return res.data;
  },

  async getTopCategories(limit = 10): Promise<TopCategoryItem[]> {
    const res = await api.get<TopCategoryItem[]>('/admin/analytics/categories/top', {
      params: { limit },
    });
    return res.data;
  },

  async getOrderStatusSummary(): Promise<OrderStatusSummaryResponse> {
    const res = await api.get<OrderStatusSummaryResponse>(
      '/admin/analytics/orders/status-summary'
    );
    return res.data;
  },

  async getOrders(): Promise<OrderResponse[]> {
    const res = await api.get<OrderResponse[] | { value: OrderResponse[] }>('/admin/orders');
    return Array.isArray(res.data) ? res.data : res.data?.value ?? [];
  },

  async updateOrderStatus(orderId: number, status: string): Promise<OrderResponse> {
    const res = await api.put<OrderResponse>(`/admin/orders/${orderId}/status`, { status });
    return res.data;
  },

  async getUsers(): Promise<AdminUserItem[]> {
    const res = await api.get<AdminUserItem[]>('/admin/users');
    return res.data;
  },

  async createProduct(payload: ProductPayload): Promise<Product> {
    const res = await api.post<Product>('/products', payload);
    return res.data;
  },

  async updateProduct(id: number, payload: ProductPayload): Promise<Product> {
    const res = await api.put<Product>(`/products/${id}`, payload);
    return res.data;
  },

  async deleteProduct(id: number): Promise<void> {
    await api.delete(`/products/${id}`);
  },

  async uploadProductImage(productId: number, file: File): Promise<Product> {
    const formData = new FormData();
    formData.append('file', file);
    const res = await api.post<Product>(`/admin/products/${productId}/image`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return res.data;
  },

  async createCategory(payload: { name: string; description?: string }): Promise<Category> {
    const res = await api.post<Category>('/categories', payload);
    return res.data;
  },

  async updateCategory(
    id: number,
    payload: { name: string; description?: string }
  ): Promise<Category> {
    const res = await api.put<Category>(`/categories/${id}`, payload);
    return res.data;
  },

  async deleteCategory(id: number): Promise<void> {
    await api.delete(`/categories/${id}`);
  },
};
