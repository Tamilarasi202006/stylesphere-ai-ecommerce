import api from '../lib/api';

export interface Category {
  id: number;
  name: string;
  description?: string | null;
}

export const categoryService = {
  async getCategories(): Promise<Category[]> {
    const res = await api.get<Category[] | { items: Category[] }>('/categories');
    return Array.isArray(res.data) ? res.data : res.data?.items ?? [];
  },
};
