"""Rule-based Smart Natural Language Search service (read-only, no LLM)."""

import re
from decimal import Decimal
from typing import Optional

from app.models.schemas import (
    ParsedFilters,
    ProductItem,
    SearchResultItem,
    SmartSearchResponse,
)
from app.services.outfit_service import (
    COLOR_FAMILIES,
    OCCASION_KEYWORDS,
    _occasion_terms,
    get_color_family,
)

_MAX_PRICE_RE = re.compile(
    r"\b(?:under|below|less\s+than|up\s*to|upto|max)\s+(?:rs\.?|inr|₹)?\s*([\d,]+(?:\.\d{1,2})?)",
    re.IGNORECASE,
)
_MIN_PRICE_RE = re.compile(
    r"\b(?:above|over|more\s+than|min|starting\s+from)\s+(?:rs\.?|inr|₹)?\s*([\d,]+(?:\.\d{1,2})?)",
    re.IGNORECASE,
)
_BRAND_PHRASE_RE = re.compile(r"\b(?:from|by)\s+([a-zA-Z0-9&'_-]+)", re.IGNORECASE)

_STOP_WORDS = {
    "a", "an", "the", "and", "or", "for", "with", "in", "on", "of", "to",
    "me", "show", "find", "looking", "want", "need", "under", "below", "less",
    "than", "above", "over", "more", "from", "by", "rs", "inr", "upto", "up",
    "max", "min", "starting",
}


def _to_decimal(raw: str) -> Decimal:
    return Decimal(raw.replace(",", ""))


def _singular_stem(word: str) -> str:
    w = word.strip().lower()
    if w.endswith("ies") and len(w) > 4:
        return w[:-3] + "y"
    if w.endswith(("ches", "shes", "sses", "xes", "zes")) and len(w) > 4:
        return w[:-2]
    if w.endswith("s") and not w.endswith("ss") and len(w) > 3:
        return w[:-1]
    return w


def parse_query(query: str, catalog: list[ProductItem]) -> ParsedFilters:
    """Extracts structured filters and remaining keywords from a natural-language query."""
    working = query.strip()
    lower = working.lower()

    max_price: Optional[Decimal] = None
    min_price: Optional[Decimal] = None
    consumed_spans: list[str] = []

    max_match = _MAX_PRICE_RE.search(working)
    if max_match:
        max_price = _to_decimal(max_match.group(1))
        consumed_spans.append(max_match.group(0).lower())

    min_match = _MIN_PRICE_RE.search(working)
    if min_match:
        min_price = _to_decimal(min_match.group(1))
        consumed_spans.append(min_match.group(0).lower())

    # Brand extraction: prefer explicit "from <brand>" / "by <brand>", then known catalog brands
    known_brands = {
        p.brand.strip().lower(): p.brand.strip()
        for p in catalog
        if p.brand and p.brand.strip()
    }
    brand: Optional[str] = None
    brand_match = _BRAND_PHRASE_RE.search(working)
    if brand_match:
        raw_brand = brand_match.group(1).strip()
        brand = known_brands.get(raw_brand.lower(), raw_brand)
        consumed_spans.append(brand_match.group(0).lower())
    else:
        for b_lower, b_display in sorted(known_brands.items(), key=lambda x: -len(x[0])):
            if re.search(rf"\b{re.escape(b_lower)}\b", lower):
                brand = b_display
                consumed_spans.append(b_lower)
                break

    # Color extraction from known color family members
    all_colors = sorted(
        {c for members in COLOR_FAMILIES.values() for c in members},
        key=lambda c: -len(c),
    )
    color: Optional[str] = None
    for c in all_colors:
        if re.search(rf"\b{re.escape(c)}\b", lower):
            color = c
            consumed_spans.append(c)
            break

    # Occasion extraction
    occasion: Optional[str] = None
    for occ in OCCASION_KEYWORDS:
        if re.search(rf"\b{re.escape(occ)}\b", lower):
            occasion = occ
            consumed_spans.append(occ)
            break

    # Category extraction from known catalog categories (supports singular/plural)
    known_categories = {
        p.categoryName.strip().lower(): p.categoryName.strip()
        for p in catalog
        if p.categoryName and p.categoryName.strip()
    }
    category: Optional[str] = None
    tokens = re.findall(r"[a-zA-Z0-9&'-]+", lower)
    for cat_lower, cat_display in sorted(known_categories.items(), key=lambda x: -len(x[0])):
        cat_stem = _singular_stem(cat_lower)
        if re.search(rf"\b{re.escape(cat_lower)}\b", lower):
            category = cat_display
            consumed_spans.append(cat_lower)
            break
        if any(_singular_stem(t) == cat_stem for t in tokens):
            category = cat_display
            for t in tokens:
                if _singular_stem(t) == cat_stem:
                    consumed_spans.append(t)
            break

    # Build remaining keywords
    remainder = lower
    for span in consumed_spans:
        remainder = remainder.replace(span, " ")
    raw_keywords = re.findall(r"[a-z]{2,}", remainder)
    keywords = [k for k in raw_keywords if k not in _STOP_WORDS]

    return ParsedFilters(
        color=color,
        occasion=occasion,
        category=category,
        brand=brand,
        minPrice=min_price,
        maxPrice=max_price,
        keywords=keywords,
    )


def search_catalog(
    query: str,
    catalog: list[ProductItem],
    max_results: int = 10,
) -> SmartSearchResponse:
    """Filters in-stock products using parsed constraints and returns ranked results."""
    clean_query = query.strip()
    if not clean_query:
        raise ValueError("Search query must not be blank")

    filters = parse_query(clean_query, catalog)
    matches: list[SearchResultItem] = []

    for product in catalog:
        if product.stock <= 0:
            continue

        # Strict numeric / structural constraints
        if filters.maxPrice is not None and product.effectivePrice > filters.maxPrice:
            continue
        if filters.minPrice is not None and product.effectivePrice < filters.minPrice:
            continue
        if filters.category and product.categoryName.strip().lower() != filters.category.lower():
            continue
        if filters.brand:
            if not product.brand or product.brand.strip().lower() != filters.brand.lower():
                continue

        score = 1.0
        reasons: list[str] = []

        if filters.category:
            score += 4.0
            reasons.append(f"matches {filters.category} category")

        if filters.brand:
            score += 3.0
            reasons.append(f"is from {product.brand}")

        if filters.color:
            want_family = get_color_family(filters.color)
            have_family = get_color_family(product.color)
            if want_family and have_family and want_family == have_family:
                score += 3.0
                reasons.append(f"matches {filters.color} color")

        if filters.occasion:
            terms = _occasion_terms(filters.occasion)
            haystack = f"{product.name or ''} {product.description or ''}".lower()
            if any(term in haystack for term in terms):
                score += 3.0
                reasons.append(f"suits {filters.occasion} occasion")

        if filters.keywords:
            haystack = f"{product.name or ''} {product.description or ''}".lower()
            matched_kw = [kw for kw in filters.keywords if kw in haystack]
            if matched_kw:
                score += 1.5 * len(matched_kw)
                reasons.append(f"matches keyword(s): {', '.join(matched_kw)}")

        if filters.maxPrice is not None or filters.minPrice is not None:
            score += 1.0
            reasons.append("is within the requested price range")

        if not reasons:
            explanation = "Matches your search criteria and is in stock."
        elif len(reasons) == 1:
            explanation = f"Selected because it {reasons[0]}."
        else:
            explanation = f"Selected because it {', '.join(reasons[:-1])}, and {reasons[-1]}."

        matches.append(
            SearchResultItem(
                score=round(score, 2),
                explanation=explanation,
                product=product,
            )
        )

    matches.sort(
        key=lambda item: (item.score, -float(item.product.effectivePrice), -item.product.id),
        reverse=True,
    )

    return SmartSearchResponse(
        query=clean_query,
        parsedFilters=filters,
        totalMatches=len(matches),
        results=matches[:max_results],
    )
