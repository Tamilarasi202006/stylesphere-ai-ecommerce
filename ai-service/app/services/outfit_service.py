"""Rule-based outfit recommendation engine (read-only, no LLM)."""

from decimal import Decimal, ROUND_HALF_UP
from typing import Optional
from sqlalchemy import text
from sqlalchemy.orm import Session

from app.models.schemas import OutfitRecommendResponse, OutfitSlot, ProductItem

# Priority order: highest-priority first. Under budget pressure, slots are dropped from the end.
OUTFIT_SLOTS: list[str] = [
    "Handbags",
    "Footwear",
    "Jewellery",
    "Watches",
    "Perfumes",
    "Beauty Products",
    "Sunglasses",
    "Accessories",
]

# Maps common color names to broader families for harmonious matching
COLOR_FAMILIES: dict[str, set[str]] = {
    "neutral_dark": {"black", "charcoal", "graphite", "grey", "gray", "slate"},
    "neutral_light": {"white", "ivory", "cream", "off-white", "pearl", "silver"},
    "warm_earth": {"brown", "tan", "beige", "camel", "khaki", "nude", "taupe"},
    "red_pink": {"red", "maroon", "burgundy", "crimson", "pink", "rose", "blush", "coral"},
    "blue": {"blue", "navy", "indigo", "cobalt", "teal", "cyan", "sky"},
    "green": {"green", "olive", "emerald", "mint", "sage", "forest"},
    "purple": {"purple", "violet", "lavender", "plum", "lilac", "mauve"},
    "gold_yellow": {"gold", "golden", "yellow", "mustard", "amber", "champagne"},
}

OCCASION_KEYWORDS: dict[str, set[str]] = {
    "party": {"party", "evening", "cocktail", "glam", "sequin", "festive", "shimmer", "night"},
    "wedding": {"wedding", "bridal", "ethnic", "festive", "gold", "silk", "embroidered", "traditional"},
    "office": {"office", "formal", "work", "classic", "structured", "minimal", "tailored", "blazer"},
    "casual": {"casual", "everyday", "daily", "comfort", "relaxed", "cotton", "linen", "weekend"},
    "summer": {"summer", "breezy", "linen", "light", "floral", "sun", "beach"},
}


def compute_effective_price(price: Decimal, discount: Optional[Decimal]) -> Decimal:
    """Returns final price after percentage discount, rounded HALF_UP to 2 decimal places."""
    safe_price = max(Decimal("0.00"), Decimal(str(price)))
    safe_discount = Decimal(str(discount)) if discount is not None else Decimal("0.00")
    safe_discount = min(max(safe_discount, Decimal("0.00")), Decimal("100.00"))
    factor = (Decimal("100") - safe_discount) / Decimal("100")
    return (safe_price * factor).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)


def get_color_family(color: Optional[str]) -> Optional[str]:
    if not color:
        return None
    normalized = color.strip().lower()
    for family, members in COLOR_FAMILIES.items():
        if normalized in members or any(m in normalized for m in members):
            return family
    return normalized


def _occasion_terms(occasion: str) -> set[str]:
    key = occasion.strip().lower()
    terms = {key}
    if key in OCCASION_KEYWORDS:
        terms.update(OCCASION_KEYWORDS[key])
    return terms


def derive_occasion(product: ProductItem) -> Optional[str]:
    """Derives an occasion label from product name and description keywords."""
    haystack = f"{product.name or ''} {product.description or ''}".lower()
    best_occasion = None
    best_hits = 0
    for occasion, keywords in OCCASION_KEYWORDS.items():
        hits = sum(1 for kw in keywords if kw in haystack)
        if hits > best_hits:
            best_hits = hits
            best_occasion = occasion
    return best_occasion


def score_candidate(
    anchor: ProductItem,
    candidate: ProductItem,
    occasion: Optional[str] = None,
) -> float:
    """Scores an in-stock candidate product against the anchor product."""
    if candidate.stock <= 0:
        return -1.0

    score = 1.0  # Base score for being in stock

    # Color family match bonus
    anchor_family = get_color_family(anchor.color)
    candidate_family = get_color_family(candidate.color)
    if anchor_family and candidate_family and anchor_family == candidate_family:
        score += 3.0

    # Same brand bonus (case-insensitive)
    if anchor.brand and candidate.brand:
        if anchor.brand.strip().lower() == candidate.brand.strip().lower():
            score += 2.0

    # Price band closeness bonus (up to +2.0)
    anchor_price = float(anchor.effectivePrice)
    candidate_price = float(candidate.effectivePrice)
    if anchor_price > 0:
        ratio_diff = abs(candidate_price - anchor_price) / anchor_price
        price_bonus = max(0.0, 2.0 - min(ratio_diff, 2.0))
        score += round(price_bonus, 3)

    # Occasion keyword match bonus in name or description
    if occasion and occasion.strip():
        terms = _occasion_terms(occasion)
        haystack = f"{candidate.name or ''} {candidate.description or ''}".lower()
        if any(term in haystack for term in terms):
            score += 3.0

    return round(score, 3)


def recommend_outfit_from_catalog(
    anchor: ProductItem,
    catalog: list[ProductItem],
    occasion: Optional[str] = None,
    budget: Optional[Decimal] = None,
) -> OutfitRecommendResponse:
    """
    Pure in-memory recommendation logic (easy to unit test without MySQL).
    Picks the best in-stock product per slot and applies greedy budget pruning
    (drops lowest-priority slots first until totalPrice <= budget).
    """
    effective_occasion = occasion.strip() if occasion and occasion.strip() else derive_occasion(anchor)
    selected: list[OutfitSlot] = []

    for slot_name in OUTFIT_SLOTS:
        candidates = [
            p
            for p in catalog
            if p.id != anchor.id
            and p.stock > 0
            and p.categoryName.strip().lower() == slot_name.lower()
        ]
        if not candidates:
            continue

        ranked = sorted(
            candidates,
            key=lambda p: (score_candidate(anchor, p, effective_occasion), -float(p.effectivePrice), -p.id),
            reverse=True,
        )
        best = ranked[0]
        selected.append(
            OutfitSlot(
                slot=slot_name,
                score=score_candidate(anchor, best, effective_occasion),
                product=best,
            )
        )

    def calc_total(items: list[OutfitSlot]) -> Decimal:
        total = anchor.effectivePrice + sum((s.product.effectivePrice for s in items), Decimal("0.00"))
        return total.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)

    # Greedy budget enforcement: drop lowest-priority slot first (end of OUTFIT_SLOTS)
    if budget is not None:
        max_budget = Decimal(str(budget)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
        while selected and calc_total(selected) > max_budget:
            selected.pop()

    return OutfitRecommendResponse(
        anchor=anchor,
        occasion=effective_occasion,
        budget=Decimal(str(budget)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
        if budget is not None
        else None,
        slots=selected,
        totalPrice=calc_total(selected),
    )


def fetch_catalog(db: Session) -> list[ProductItem]:
    """Reads products joined with categories from MySQL (strictly SELECT / read-only)."""
    query = text(
        """
        SELECT p.id, p.name, p.description, p.price, p.discount, p.stock,
               p.brand, p.color, p.size, p.image_url, p.category_id,
               c.name AS category_name
        FROM products p
        JOIN categories c ON p.category_id = c.id
        """
    )
    rows = db.execute(query).mappings().all()
    items: list[ProductItem] = []
    for row in rows:
        price = Decimal(str(row["price"])) if row["price"] is not None else Decimal("0.00")
        discount = Decimal(str(row["discount"])) if row["discount"] is not None else Decimal("0.00")
        items.append(
            ProductItem(
                id=int(row["id"]),
                name=row["name"] or "",
                description=row["description"],
                price=price.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP),
                discount=discount.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP),
                effectivePrice=compute_effective_price(price, discount),
                stock=int(row["stock"] or 0),
                brand=row["brand"],
                color=row["color"],
                size=row["size"],
                imageUrl=row["image_url"],
                categoryId=int(row["category_id"]),
                categoryName=row["category_name"] or "",
            )
        )
    return items
