"""Pydantic schemas for the StyleSphere AI outfit recommendation service."""

from decimal import Decimal
from typing import Optional
from pydantic import BaseModel, Field


class HealthResponse(BaseModel):
    status: str = "UP"


class OutfitRecommendRequest(BaseModel):
    productId: int = Field(..., gt=0, description="ID of the anchor product")
    occasion: Optional[str] = Field(
        default=None,
        max_length=60,
        description="Optional occasion keyword such as party, office, wedding, casual",
    )
    budget: Optional[Decimal] = Field(
        default=None,
        ge=0,
        description="Optional maximum total outfit budget",
    )


class ProductItem(BaseModel):
    id: int
    name: str
    description: Optional[str] = None
    price: Decimal
    discount: Decimal = Decimal("0.00")
    effectivePrice: Decimal
    stock: int
    brand: Optional[str] = None
    color: Optional[str] = None
    size: Optional[str] = None
    imageUrl: Optional[str] = None
    categoryId: int
    categoryName: str


class OutfitSlot(BaseModel):
    slot: str
    score: float
    product: ProductItem


class OutfitRecommendResponse(BaseModel):
    anchor: ProductItem
    occasion: Optional[str] = None
    budget: Optional[Decimal] = None
    slots: list[OutfitSlot]
    totalPrice: Decimal


class OccasionPlanRequest(BaseModel):
    occasion: str = Field(
        ...,
        min_length=1,
        max_length=60,
        description="Target occasion such as Wedding, Party, Office, Casual",
    )
    budget: Decimal = Field(
        ...,
        gt=0,
        description="Total outfit budget",
    )
    preferredColor: Optional[str] = Field(
        default=None,
        max_length=40,
        description="Optional preferred color or color family",
    )
    preferredBrand: Optional[str] = Field(
        default=None,
        max_length=60,
        description="Optional preferred brand name",
    )


class OccasionItem(BaseModel):
    slot: str
    score: float
    explanation: str
    product: ProductItem


class OccasionPlanResponse(BaseModel):
    occasion: str
    budget: Decimal
    preferredColor: Optional[str] = None
    preferredBrand: Optional[str] = None
    items: list[OccasionItem]
    totalPrice: Decimal
    remainingBudget: Decimal
    recommendationScore: float


class BudgetPlanRequest(BaseModel):
    budget: Decimal = Field(..., gt=0, description="Maximum total bundle budget")
    categories: Optional[list[str]] = Field(
        default=None,
        description="Optional list of category names to restrict recommendations",
    )
    preferredColor: Optional[str] = Field(default=None, max_length=40)
    preferredBrand: Optional[str] = Field(default=None, max_length=60)
    occasion: Optional[str] = Field(default=None, max_length=60)


class BudgetItem(BaseModel):
    score: float
    savings: Decimal
    explanation: str
    product: ProductItem


class BudgetPlanResponse(BaseModel):
    budget: Decimal
    categories: Optional[list[str]] = None
    preferredColor: Optional[str] = None
    preferredBrand: Optional[str] = None
    occasion: Optional[str] = None
    items: list[BudgetItem]
    totalPrice: Decimal
    remainingBudget: Decimal
    savingsAmount: Decimal
    recommendationScore: float


class AlternativesRequest(BaseModel):
    productId: int = Field(..., gt=0, description="ID of the original product")
    maxResults: int = Field(
        default=5,
        ge=1,
        le=20,
        description="Maximum number of alternative products to return",
    )


class AlternativeItem(BaseModel):
    similarityScore: float
    explanation: str
    product: ProductItem


class AlternativesResponse(BaseModel):
    originalProduct: ProductItem
    alternatives: list[AlternativeItem]


class SmartSearchRequest(BaseModel):
    query: str = Field(..., min_length=1, max_length=200, description="Natural-language search query")
    maxResults: int = Field(default=10, ge=1, le=50)


class ParsedFilters(BaseModel):
    color: Optional[str] = None
    occasion: Optional[str] = None
    category: Optional[str] = None
    brand: Optional[str] = None
    minPrice: Optional[Decimal] = None
    maxPrice: Optional[Decimal] = None
    keywords: list[str] = []


class SearchResultItem(BaseModel):
    score: float
    explanation: str
    product: ProductItem


class SmartSearchResponse(BaseModel):
    query: str
    parsedFilters: ParsedFilters
    totalMatches: int
    results: list[SearchResultItem]


class AssistantChatRequest(BaseModel):
    message: str = Field(..., min_length=1, max_length=500, description="User chat message")


class AssistantChatResponse(BaseModel):
    detectedIntent: str
    assistantReply: str
    recommendedProducts: list[ProductItem] = []
    suggestedNextActions: list[str] = []
