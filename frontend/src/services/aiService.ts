import api from '../lib/api';

export interface AiProductItem {
  id: number;
  name: string;
  description?: string | null;
  price: number | string;
  discount?: number | string;
  effectivePrice: number | string;
  stock: number;
  brand?: string | null;
  color?: string | null;
  size?: string | null;
  imageUrl?: string | null;
  categoryId: number;
  categoryName: string;
}

export interface OutfitRecommendResponse {
  anchor: AiProductItem;
  occasion?: string | null;
  budget?: number | string | null;
  slots: Array<{ slot: string; score: number; product: AiProductItem }>;
  totalPrice: number | string;
}

export interface OccasionPlanResponse {
  occasion: string;
  budget: number | string;
  items: Array<{ slot: string; score: number; explanation: string; product: AiProductItem }>;
  totalPrice: number | string;
  remainingBudget: number | string;
  recommendationScore: number;
}

export interface BudgetPlanResponse {
  budget: number | string;
  items: Array<{ score: number; savings: number | string; explanation: string; product: AiProductItem }>;
  totalPrice: number | string;
  remainingBudget: number | string;
  savingsAmount: number | string;
  recommendationScore: number;
}

export interface AlternativesResponse {
  originalProduct: AiProductItem;
  alternatives: Array<{ similarityScore: number; explanation: string; product: AiProductItem }>;
}

export interface SmartSearchResponse {
  query: string;
  parsedFilters: {
    color?: string | null;
    occasion?: string | null;
    category?: string | null;
    brand?: string | null;
    minPrice?: number | string | null;
    maxPrice?: number | string | null;
    keywords: string[];
  };
  totalMatches: number;
  results: Array<{ score: number; explanation: string; product: AiProductItem }>;
}

export interface AssistantChatResponse {
  detectedIntent: string;
  assistantReply: string;
  recommendedProducts: AiProductItem[];
  suggestedNextActions: string[];
}

export const aiService = {
  async recommendOutfit(payload: {
    productId: number;
    occasion?: string;
    budget?: number;
  }): Promise<OutfitRecommendResponse> {
    const res = await api.post<OutfitRecommendResponse>('/ai/recommend/outfit', payload);
    return res.data;
  },

  async recommendOccasion(payload: {
    occasion: string;
    budget: number;
    preferredColor?: string;
    preferredBrand?: string;
  }): Promise<OccasionPlanResponse> {
    const res = await api.post<OccasionPlanResponse>('/ai/recommend/occasion', payload);
    return res.data;
  },

  async recommendBudget(payload: {
    budget: number;
    categories?: string[];
    preferredColor?: string;
    preferredBrand?: string;
    occasion?: string;
  }): Promise<BudgetPlanResponse> {
    const res = await api.post<BudgetPlanResponse>('/ai/recommend/budget', payload);
    return res.data;
  },

  async recommendAlternatives(payload: {
    productId: number;
    maxResults?: number;
  }): Promise<AlternativesResponse> {
    const res = await api.post<AlternativesResponse>('/ai/recommend/alternatives', payload);
    return res.data;
  },

  async recommendSearch(payload: {
    query: string;
    maxResults?: number;
  }): Promise<SmartSearchResponse> {
    const res = await api.post<SmartSearchResponse>('/ai/recommend/search', payload);
    return res.data;
  },

  async assistantChat(message: string): Promise<AssistantChatResponse> {
    const res = await api.post<AssistantChatResponse>('/ai/assistant/chat', { message });
    return res.data;
  },
};
