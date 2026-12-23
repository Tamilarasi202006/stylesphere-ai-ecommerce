"""Rule-based AI Brand Alternatives service (read-only, no LLM)."""

import re
from app.models.schemas import AlternativeItem, AlternativesResponse, ProductItem
from app.services.outfit_service import derive_occasion, get_color_family

_STOP_WORDS = {
    "the", "and", "for", "with", "from", "that", "this", "your", "our", "are",
    "was", "but", "not", "you", "all", "can", "had", "her", "him", "one", "out",
    "very", "wear", "new", "best", "size", "color",
}


def _extract_keywords(product: ProductItem) -> set[str]:
    text = f"{product.name or ''} {product.description or ''}".lower()
    tokens = re.findall(r"[a-z]{3,}", text)
    return {t for t in tokens if t not in _STOP_WORDS}


def _score_and_explain_alternative(
    original: ProductItem,
    candidate: ProductItem,
) -> tuple[float, str]:
    score = 0.0
    reasons: list[str] = []

    # Category match
    if original.categoryName.strip().lower() == candidate.categoryName.strip().lower():
        score += 4.0
        reasons.append(f"same {original.categoryName} category")

    # Color / color family match
    if original.color and candidate.color:
        if original.color.strip().lower() == candidate.color.strip().lower():
            score += 3.0
            reasons.append(f"matching {candidate.color.strip().lower()} color")
        else:
            orig_family = get_color_family(original.color)
            cand_family = get_color_family(candidate.color)
            if orig_family and cand_family and orig_family == cand_family:
                score += 2.0
                reasons.append("similar color family")

    # Price range closeness (±20% preferred)
    orig_price = float(original.effectivePrice)
    cand_price = float(candidate.effectivePrice)
    if orig_price > 0:
        ratio = abs(cand_price - orig_price) / orig_price
        if ratio <= 0.20:
            score += 2.5
            reasons.append("similar price range (±20%)")
        elif ratio <= 0.40:
            score += 1.0
            reasons.append("comparable price range")

    # Occasion similarity
    orig_occasion = derive_occasion(original)
    cand_occasion = derive_occasion(candidate)
    if orig_occasion and cand_occasion and orig_occasion == cand_occasion:
        score += 2.0
        reasons.append(f"same {orig_occasion} occasion")

    # Style keyword overlap
    shared_keywords = _extract_keywords(original) & _extract_keywords(candidate)
    if shared_keywords:
        score += 1.5
        reasons.append("similar style")

    brand_label = candidate.brand.strip() if candidate.brand else "another brand"
    if not reasons:
        explanation = f"In-stock alternative from {brand_label}."
    elif len(reasons) == 1:
        explanation = f"Alternative from {brand_label} with {reasons[0]}."
    else:
        explanation = (
            f"Alternative from {brand_label} with {', '.join(reasons[:-1])}, and {reasons[-1]}."
        )

    return round(score, 2), explanation


def recommend_alternatives_from_catalog(
    original: ProductItem,
    catalog: list[ProductItem],
    max_results: int = 5,
) -> AlternativesResponse:
    """
    Finds similar in-stock alternatives from different brands.
    Falls back to same-brand products only when no different-brand candidates exist.
    """
    orig_brand = original.brand.strip().lower() if original.brand else ""
    orig_price = float(original.effectivePrice)

    in_stock_others = [
        p for p in catalog if p.id != original.id and p.stock > 0
    ]

    different_brand = [
        p
        for p in in_stock_others
        if (p.brand.strip().lower() if p.brand else "") != orig_brand
    ]

    pool = different_brand if different_brand else in_stock_others
    if not pool:
        return AlternativesResponse(originalProduct=original, alternatives=[])

    scored = [
        (_score_and_explain_alternative(original, p), p) for p in pool
    ]
    scored.sort(
        key=lambda entry: (
            entry[0][0],
            -abs(float(entry[1].effectivePrice) - orig_price),
            -entry[1].id,
        ),
        reverse=True,
    )

    alternatives = [
        AlternativeItem(
            similarityScore=score,
            explanation=explanation,
            product=product,
        )
        for (score, explanation), product in scored[:max_results]
    ]

    return AlternativesResponse(
        originalProduct=original,
        alternatives=alternatives,
    )
