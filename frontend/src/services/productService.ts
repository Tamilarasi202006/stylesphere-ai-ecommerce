import api from '../lib/api';
import type { PageResponse, Product } from '../types';

export interface ProductQueryParams {
  q?: string;
  categoryId?: number;
  sort?: string;
  page?: number;
  size?: number;
}

export const productService = {
  async getProducts(params: ProductQueryParams = {}): Promise<PageResponse<Product>> {
    const cleanParams: Record<string, string | number> = {};
    if (params.q) cleanParams.q = params.q;
    if (params.categoryId) cleanParams.categoryId = params.categoryId;
    if (params.sort) cleanParams.sort = params.sort;
    if (params.page !== undefined) cleanParams.page = params.page;
    if (params.size !== undefined) cleanParams.size = params.size;

    const res = await api.get<PageResponse<Product>>('/products', { params: cleanParams });
    return res.data;
  },

  async getProductById(id: number | string): Promise<Product> {
    const res = await api.get<Product>(`/products/${id}`);
    return res.data;
  },
};
