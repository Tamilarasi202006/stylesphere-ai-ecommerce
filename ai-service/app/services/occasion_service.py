"""Rule-based AI Occasion Planner service (read-only, no LLM)."""

from decimal import Decimal, ROUND_HALF_UP
from typing import Optional

from app.models.schemas import OccasionItem, OccasionPlanResponse, ProductItem
from app.services.outfit_service import _occasion_terms, get_color_family

# Priority order: Dress is required (never dropped); accessories drop from the end under low budget.
OCCASION_SLOTS: list[tuple[str, set[str]]] = [
    ("Dress", {"dress", "dresses"}),
    ("Handbag", {"handbag", "handbags"}),
    ("Footwear", {"footwear", "shoes"}),
    ("Jewellery", {"jewellery", "jewelry"}),
    ("Watch", {"watch", "watches"}),
    ("Perfume", {"perfume", "perfumes"}),
]


def _matches_slot(category_name: str, aliases: set[str]) -> bool:
    return category_name.strip().lower() in aliases


def _score_and_explain(
    product: ProductItem,
    occasion: str,
    preferred_color: Optional[str],
    preferred_brand: Optional[str],
    budget: Decimal,
) -> tuple[float, str]:
    """Scores an in-stock candidate and builds a plain-English explanation."""
    if product.stock <= 0:
        return -1.0, "Out of stock"

    score = 1.0  # Base score for being in stock
    reasons: list[str] = []

    # Occasion keyword match in name or description
    terms = _occasion_terms(occasion)
    haystack = f"{product.name or ''} {product.description or ''}".lower()
    if any(term in haystack for term in terms):
        score += 4.0
        reasons.append(f"matches the {occasion.strip().lower()} occasion")

    # Preferred color family match
    if preferred_color and preferred_color.strip():
        want_family = get_color_family(preferred_color)
        have_family = get_color_family(product.color)
        if want_family and have_family and want_family == have_family:
            score += 3.0
            reasons.append(f"{preferred_color.strip().lower()} color preference")

    # Preferred brand match (case-insensitive)
    if preferred_brand and preferred_brand.strip() and product.brand:
        if product.brand.strip().lower() == preferred_brand.strip().lower():
            score += 2.0
            reasons.append(f"{product.brand.strip()} brand preference")

    # Budget fit check
    if product.effectivePrice <= budget:
        score += 1.0
        reasons.append("fits the remaining budget")

    if not reasons:
        explanation = "Selected as the best available in-stock option for this category."
    elif len(reasons) == 1:
        explanation = f"Selected because it {reasons[0]}."
    else:
        explanation = f"Selected because it {', '.join(reasons[:-1])}, and {reasons[-1]}."

    return round(score, 2), explanation


def _calc_total(items: list[OccasionItem]) -> Decimal:
    total = sum((i.product.effectivePrice for i in items), Decimal("0.00"))
    return total.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)


def plan_occasion_from_catalog(
    catalog: list[ProductItem],
    occasion: str,
    budget: Decimal,
    preferred_color: Optional[str] = None,
    preferred_brand: Optional[str] = None,
) -> OccasionPlanResponse:
    """
    Plans a complete outfit from an in-memory catalog.
    Always keeps the Dress slot; drops lowest-priority accessories first when over budget.
    """
    clean_occasion = occasion.strip()
    if not clean_occasion:
        raise ValueError("Occasion must not be blank")

    max_budget = Decimal(str(budget)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    clean_color = preferred_color.strip() if preferred_color and preferred_color.strip() else None
    clean_brand = preferred_brand.strip() if preferred_brand and preferred_brand.strip() else None

    selected: list[OccasionItem] = []

    for slot_name, aliases in OCCASION_SLOTS:
        candidates = [
            p for p in catalog if p.stock > 0 and _matches_slot(p.categoryName, aliases)
        ]
        if not candidates:
            if slot_name == "Dress":
                raise LookupError("No in-stock dress found to build an outfit plan")
            continue

        scored = [
            (
                _score_and_explain(p, clean_occasion, clean_color, clean_brand, max_budget),
                p,
            )
            for p in candidates
        ]
        # Highest score first; break ties by lower effective price, then lower ID
        scored.sort(
            key=lambda entry: (entry[0][0], -float(entry[1].effectivePrice), -entry[1].id),
            reverse=True,
        )
        (best_score, best_explanation), best_product = scored[0]

        selected.append(
            OccasionItem(
                slot=slot_name,
                score=best_score,
                explanation=best_explanation,
                product=best_product,
            )
        )

    # Drop lowest-priority optional accessory first; never remove Dress (index 0)
    while len(selected) > 1 and _calc_total(selected) > max_budget:
        selected.pop()

    total_price = _calc_total(selected)
    remaining_budget = (max_budget - total_price).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    recommendation_score = round(sum(i.score for i in selected), 2)

    return OccasionPlanResponse(
        occasion=clean_occasion,
        budget=max_budget,
        preferredColor=clean_color,
        preferredBrand=clean_brand,
        items=selected,
        totalPrice=total_price,
        remainingBudget=remaining_budget,
        recommendationScore=recommendation_score,
    )
