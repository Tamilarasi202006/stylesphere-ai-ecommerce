"""Rule-based Fashion Assistant Chat service (reuses existing AI services, no LLM)."""

import re
from decimal import Decimal

from app.models.schemas import AssistantChatResponse, ProductItem
from app.services.alternatives_service import recommend_alternatives_from_catalog
from app.services.budget_service import plan_budget_from_catalog
from app.services.occasion_service import plan_occasion_from_catalog
from app.services.outfit_service import recommend_outfit_from_catalog
from app.services.search_service import parse_query, search_catalog

_PRODUCT_ID_RE = re.compile(r"\b(?:product|item|id)\s*#?\s*(\d+)\b", re.IGNORECASE)
_GREETING_RE = re.compile(
    r"^\s*(?:hi|hello|hey|good\s+morning|good\s+afternoon|good\s+evening|namaste)\b",
    re.IGNORECASE,
)
_HELP_RE = re.compile(
    r"\b(?:what\s+can\s+you\s+do|help|how\s+does\s+this\s+work|features|options)\b",
    re.IGNORECASE,
)
_ALTERNATIVE_RE = re.compile(
    r"\b(?:alternative|alternatives|similar|other\s+brand|different\s+brand|dupe)\b",
    re.IGNORECASE,
)
_OUTFIT_RE = re.compile(
    r"\b(?:pair\s+with|match\s+with|style\s+with|complete\s+outfit|outfit\s+for\s+product)\b",
    re.IGNORECASE,
)
_OCCASION_RE = re.compile(
    r"\b(?:wedding|bridal|party|office|formal|casual|summer|cocktail|festive|date|event)\b",
    re.IGNORECASE,
)
_BUDGET_RE = re.compile(r"\b(?:budget|bundle|save|affordable|cheap|value)\b", re.IGNORECASE)
_SEARCH_RE = re.compile(r"\b(?:find|show|search|looking\s+for|buy|need|under|below|above|over)\b", re.IGNORECASE)

DEFAULT_SUGGESTIONS = [
    "Plan a wedding outfit under 8000",
    "Find a red party dress under 3000 from Zara",
    "Build a budget bundle under 5000",
    "Show alternatives for product 1",
]


def detect_intent(message: str) -> str:
    """Determines the user's intent from a natural-language chat message."""
    lower = message.strip().lower()

    if _HELP_RE.search(lower):
        return "help"
    if _GREETING_RE.search(lower) and len(lower.split()) <= 5:
        return "greeting"
    if _ALTERNATIVE_RE.search(lower):
        return "brand_alternatives"
    if _OUTFIT_RE.search(lower):
        return "outfit_recommendation"
    if _OCCASION_RE.search(lower):
        return "occasion_planning"
    if _BUDGET_RE.search(lower):
        return "budget_planning"
    if _SEARCH_RE.search(lower):
        return "product_search"
    return "unknown"


def _find_anchor_product(message: str, catalog: list[ProductItem]) -> ProductItem | None:
    id_match = _PRODUCT_ID_RE.search(message)
    if id_match:
        target_id = int(id_match.group(1))
        found = next((p for p in catalog if p.id == target_id), None)
        if found:
            return found
    return next((p for p in catalog if p.stock > 0), None)


def handle_chat_message(message: str, catalog: list[ProductItem]) -> AssistantChatResponse:
    """Processes a chat message using rule-based intent routing and existing services."""
    clean_message = message.strip()
    if not clean_message:
        raise ValueError("Message must not be blank")

    intent = detect_intent(clean_message)

    if intent == "greeting":
        return AssistantChatResponse(
            detectedIntent="greeting",
            assistantReply=(
                "Hello! I'm your StyleSphere fashion assistant. "
                "Ask me to plan an occasion outfit, build a budget bundle, "
                "search products, or find brand alternatives."
            ),
            suggestedNextActions=DEFAULT_SUGGESTIONS,
        )

    if intent == "help":
        return AssistantChatResponse(
            detectedIntent="help",
            assistantReply=(
                "I can help you with: (1) complete outfit recommendations, "
                "(2) occasion outfit planning (wedding, party, office, casual), "
                "(3) budget bundle planning, (4) natural-language product search, "
                "and (5) finding similar alternatives from other brands."
            ),
            suggestedNextActions=DEFAULT_SUGGESTIONS,
        )

    if intent == "brand_alternatives":
        anchor = _find_anchor_product(clean_message, catalog)
        if anchor is None:
            return AssistantChatResponse(
                detectedIntent=intent,
                assistantReply="I couldn't find any in-stock products to compare right now.",
                suggestedNextActions=["Search for available dresses", "What can you do?"],
            )
        result = recommend_alternatives_from_catalog(anchor, catalog, max_results=5)
        products = [alt.product for alt in result.alternatives]
        reply = (
            f"Found {len(products)} alternative(s) similar to {anchor.name}."
            if products
            else f"No suitable brand alternatives were found for {anchor.name}."
        )
        return AssistantChatResponse(
            detectedIntent=intent,
            assistantReply=reply,
            recommendedProducts=products,
            suggestedNextActions=["Build a complete outfit", "Plan a wedding outfit under 8000"],
        )

    if intent == "outfit_recommendation":
        anchor = _find_anchor_product(clean_message, catalog)
        if anchor is None:
            return AssistantChatResponse(
                detectedIntent=intent,
                assistantReply="No in-stock anchor product is available to build an outfit right now.",
                suggestedNextActions=["What can you do?"],
            )
        filters = parse_query(clean_message, catalog)
        result = recommend_outfit_from_catalog(
            anchor=anchor,
            catalog=catalog,
            occasion=filters.occasion,
            budget=filters.maxPrice,
        )
        products = [result.anchor] + [slot.product for slot in result.slots]
        return AssistantChatResponse(
            detectedIntent=intent,
            assistantReply=(
                f"Here is a coordinated outfit around {anchor.name} "
                f"with {len(result.slots)} matching piece(s), totalling ₹{result.totalPrice}."
            ),
            recommendedProducts=products,
            suggestedNextActions=["Show alternatives for product " + str(anchor.id), "Build a budget bundle"],
        )

    if intent == "occasion_planning":
        filters = parse_query(clean_message, catalog)
        occasion = filters.occasion or "party"
        budget = filters.maxPrice or Decimal("10000.00")
        try:
            plan = plan_occasion_from_catalog(
                catalog=catalog,
                occasion=occasion,
                budget=budget,
                preferred_color=filters.color,
                preferred_brand=filters.brand,
            )
            products = [item.product for item in plan.items]
            return AssistantChatResponse(
                detectedIntent=intent,
                assistantReply=(
                    f"Planned a {occasion} outfit within ₹{budget}: "
                    f"{len(products)} item(s) totalling ₹{plan.totalPrice} "
                    f"(remaining budget: ₹{plan.remainingBudget})."
                ),
                recommendedProducts=products,
                suggestedNextActions=["Find alternatives from other brands", "Adjust budget under 5000"],
            )
        except LookupError:
            # Fall back to smart search when no in-stock dress exists
            search_res = search_catalog(clean_message, catalog, max_results=5)
            products = [r.product for r in search_res.results]
            return AssistantChatResponse(
                detectedIntent=intent,
                assistantReply=(
                    f"No in-stock dress was found for a full {occasion} plan, "
                    f"so here are {len(products)} matching in-stock option(s)."
                ),
                recommendedProducts=products,
                suggestedNextActions=["What can you do?"],
            )

    if intent == "budget_planning":
        filters = parse_query(clean_message, catalog)
        budget = filters.maxPrice or Decimal("5000.00")
        categories = [filters.category] if filters.category else None
        plan = plan_budget_from_catalog(
            catalog=catalog,
            budget=budget,
            categories=categories,
            preferred_color=filters.color,
            preferred_brand=filters.brand,
            occasion=filters.occasion,
        )
        products = [item.product for item in plan.items]
        return AssistantChatResponse(
            detectedIntent=intent,
            assistantReply=(
                f"Built a budget bundle of {len(products)} item(s) totalling ₹{plan.totalPrice} "
                f"within ₹{budget} (you save ₹{plan.savingsAmount})."
            ),
            recommendedProducts=products,
            suggestedNextActions=["Plan a party outfit under 8000", "Search dresses under 3000"],
        )

    if intent == "product_search":
        result = search_catalog(clean_message, catalog, max_results=5)
        products = [r.product for r in result.results]
        reply = (
            f"Found {result.totalMatches} matching product(s). Showing top {len(products)}."
            if products
            else "No in-stock products matched your search. Try a broader query or higher budget."
        )
        return AssistantChatResponse(
            detectedIntent=intent,
            assistantReply=reply,
            recommendedProducts=products,
            suggestedNextActions=DEFAULT_SUGGESTIONS[:2],
        )

    return AssistantChatResponse(
        detectedIntent="unknown",
        assistantReply=(
            "I'm not sure what you meant yet. I can help with outfit recommendations, "
            "occasion planning, budget bundles, product search, and brand alternatives."
        ),
        suggestedNextActions=DEFAULT_SUGGESTIONS,
    )
