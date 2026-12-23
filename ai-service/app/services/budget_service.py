"""Rule-based AI Budget Planner service (read-only, no LLM)."""

from decimal import Decimal, ROUND_HALF_UP
from typing import Optional

from app.models.schemas import BudgetItem, BudgetPlanResponse, ProductItem
from app.services.outfit_service import _occasion_terms, get_color_family


def _score_and_explain_budget_item(
    product: ProductItem,
    occasion: Optional[str],
    preferred_color: Optional[str],
    preferred_brand: Optional[str],
) -> tuple[float, Decimal, str]:
    """Scores an in-stock product for bundle value and builds an explanation."""
    score = 1.0
    reasons: list[str] = []

    if occasion and occasion.strip():
        terms = _occasion_terms(occasion)
        haystack = f"{product.name or ''} {product.description or ''}".lower()
        if any(term in haystack for term in terms):
            score += 4.0
            reasons.append(f"matches the {occasion.strip().lower()} occasion")

    if preferred_color and preferred_color.strip():
        want_family = get_color_family(preferred_color)
        have_family = get_color_family(product.color)
        if want_family and have_family and want_family == have_family:
            score += 3.0
            reasons.append(f"{preferred_color.strip().lower()} color preference")

    if preferred_brand and preferred_brand.strip() and product.brand:
        if product.brand.strip().lower() == preferred_brand.strip().lower():
            score += 2.0
            reasons.append(f"{product.brand.strip()} brand preference")

    savings = max(Decimal("0.00"), product.price - product.effectivePrice).quantize(
        Decimal("0.01"), rounding=ROUND_HALF_UP
    )
    if savings > Decimal("0.00"):
        score += 1.5
        reasons.append(f"saves ₹{savings}")

    reasons.append("fits your remaining budget")

    if len(reasons) == 1:
        explanation = f"Selected because it {reasons[0]}."
    else:
        explanation = f"Selected because it {', '.join(reasons[:-1])}, and {reasons[-1]}."

    return round(score, 2), savings, explanation


def plan_budget_from_catalog(
    catalog: list[ProductItem],
    budget: Decimal,
    categories: Optional[list[str]] = None,
    preferred_color: Optional[str] = None,
    preferred_brand: Optional[str] = None,
    occasion: Optional[str] = None,
) -> BudgetPlanResponse:
    """
    Builds the highest-value bundle of unique in-stock products within budget.
    Pass 1 maximizes category variety; Pass 2 fills any remaining budget.
    """
    max_budget = Decimal(str(budget)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    clean_categories = (
        [c.strip() for c in categories if c and c.strip()] if categories else None
    )
    allowed_categories = (
        {c.lower() for c in clean_categories} if clean_categories else None
    )
    clean_color = preferred_color.strip() if preferred_color and preferred_color.strip() else None
    clean_brand = preferred_brand.strip() if preferred_brand and preferred_brand.strip() else None
    clean_occasion = occasion.strip() if occasion and occasion.strip() else None

    eligible = [
        p
        for p in catalog
        if p.stock > 0
        and p.effectivePrice <= max_budget
        and (
            allowed_categories is None
            or p.categoryName.strip().lower() in allowed_categories
        )
    ]

    scored = [
        (
            _score_and_explain_budget_item(
                p, clean_occasion, clean_color, clean_brand
            ),
            p,
        )
        for p in eligible
    ]
    # Rank by highest score first, then lower effectivePrice, then lower id for determinism
    scored.sort(
        key=lambda entry: (
            entry[0][0],
            -float(entry[1].effectivePrice),
            -entry[1].id,
        ),
        reverse=True,
    )

    selected: list[BudgetItem] = []
    selected_ids: set[int] = set()
    used_categories: set[str] = set()
    running_total = Decimal("0.00")

    # Pass 1: pick at most one highest-scoring product per category for variety
    for (score, savings, explanation), product in scored:
        cat_key = product.categoryName.strip().lower()
        if cat_key in used_categories:
            continue
        if running_total + product.effectivePrice <= max_budget:
            selected.append(
                BudgetItem(
                    score=score,
                    savings=savings,
                    explanation=explanation,
                    product=product,
                )
            )
            selected_ids.add(product.id)
            used_categories.add(cat_key)
            running_total += product.effectivePrice

    # Pass 2: fill remaining budget with highest-scoring unselected products
    for (score, savings, explanation), product in scored:
        if product.id in selected_ids:
            continue
        if running_total + product.effectivePrice <= max_budget:
            selected.append(
                BudgetItem(
                    score=score,
                    savings=savings,
                    explanation=explanation,
                    product=product,
                )
            )
            selected_ids.add(product.id)
            running_total += product.effectivePrice

    total_price = running_total.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    remaining_budget = (max_budget - total_price).quantize(
        Decimal("0.01"), rounding=ROUND_HALF_UP
    )
    savings_amount = sum(
        (i.savings for i in selected), Decimal("0.00")
    ).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    recommendation_score = round(sum(i.score for i in selected), 2)

    return BudgetPlanResponse(
        budget=max_budget,
        categories=clean_categories,
        preferredColor=clean_color,
        preferredBrand=clean_brand,
        occasion=clean_occasion,
        items=selected,
        totalPrice=total_price,
        remainingBudget=remaining_budget,
        savingsAmount=savings_amount,
        recommendationScore=recommendation_score,
    )
