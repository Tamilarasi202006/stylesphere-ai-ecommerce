import api from '../lib/api';
import type { CartResponse } from '../types';

export interface WishlistItem {
  productId: number;
  name: string;
  price: number;
  discount: number;
  finalPrice: number;
  imageUrl?: string | null;
  addedAt: string;
}

export const wishlistService = {
  async getWishlist(): Promise<WishlistItem[]> {
    const res = await api.get<WishlistItem[]>('/wishlist');
    return res.data;
  },

  async addItem(productId: number): Promise<WishlistItem> {
    const res = await api.post<WishlistItem>(`/wishlist/${productId}`);
    return res.data;
  },

  async removeItem(productId: number): Promise<void> {
    await api.delete(`/wishlist/${productId}`);
  },

  async moveToCart(productId: number): Promise<CartResponse> {
    const res = await api.post<CartResponse>(`/wishlist/${productId}/move-to-cart`);
    return res.data;
  },
};
