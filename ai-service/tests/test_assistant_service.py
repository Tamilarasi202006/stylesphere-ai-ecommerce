"""Unit and endpoint tests for the rule-based Fashion Assistant Chat (no MySQL required)."""

from decimal import Decimal
from unittest.mock import patch
from fastapi.testclient import TestClient

from app.database import get_db
from app.main import app
from app.models.schemas import ProductItem
from app.services.assistant_service import handle_chat_message
from app.services.outfit_service import compute_effective_price


def _item(
    id: int,
    name: str,
    category: str,
    price: str,
    *,
    discount: str = "0.00",
    stock: int = 5,
    brand: str = "Zara",
    color: str = "Red",
    description: str = "",
) -> ProductItem:
    p = Decimal(price)
    d = Decimal(discount)
    return ProductItem(
        id=id,
        name=name,
        description=description,
        price=p,
        discount=d,
        effectivePrice=compute_effective_price(p, d),
        stock=stock,
        brand=brand,
        color=color,
        categoryId=id,
        categoryName=category,
    )


def _catalog() -> list[ProductItem]:
    return [
        _item(1, "Red Wedding Silk Dress", "Dresses", "4000.00", discount="10.00", brand="Zara", color="Red", description="Elegant wedding dress"),
        _item(2, "Crimson Wedding Dress", "Dresses", "3800.00", brand="H&M", color="Crimson", description="Wedding evening dress"),
        _item(3, "Red Bridal Clutch", "Handbags", "1800.00", brand="Zara", color="Red", description="Wedding handbag"),
        _item(4, "Black Party Heels", "Footwear", "2200.00", brand="Mango", color="Black", description="Party footwear"),
    ]


def test_greeting_and_help_intents():
    hi = handle_chat_message("Hello!", _catalog())
    assert hi.detectedIntent == "greeting"
    assert hi.suggestedNextActions

    morning = handle_chat_message("Good morning", _catalog())
    assert morning.detectedIntent == "greeting"

    help_resp = handle_chat_message("What can you do?", _catalog())
    assert help_resp.detectedIntent == "help"
    assert "occasion" in help_resp.assistantReply.lower()


def test_occasion_outfit_budget_search_and_alternative_intents():
    catalog = _catalog()

    occasion = handle_chat_message("I need something elegant for a wedding under 8000.", catalog)
    assert occasion.detectedIntent == "occasion_planning"
    assert len(occasion.recommendedProducts) >= 1

    outfit = handle_chat_message("Give me a complete outfit to pair with product 1", catalog)
    assert outfit.detectedIntent == "outfit_recommendation"
    assert outfit.recommendedProducts[0].id == 1

    budget = handle_chat_message("Build me a budget bundle under 5000", catalog)
    assert budget.detectedIntent == "budget_planning"
    assert len(budget.recommendedProducts) >= 1

    search = handle_chat_message("Find red dress under 5000 from zara", catalog)
    assert search.detectedIntent == "product_search"
    assert any(p.id == 1 for p in search.recommendedProducts)

    alts = handle_chat_message("Show brand alternatives for product 1", catalog)
    assert alts.detectedIntent == "brand_alternatives"
    assert any(p.brand == "H&M" for p in alts.recommendedProducts)


def test_unknown_message_handled_gracefully():
    resp = handle_chat_message("Tell me a joke about penguins", _catalog())
    assert resp.detectedIntent == "unknown"
    assert resp.recommendedProducts == []
    assert resp.suggestedNextActions


def test_assistant_chat_endpoint_success_and_validation_errors():
    def override_get_db():
        yield None

    app.dependency_overrides[get_db] = override_get_db
    client = TestClient(app)

    try:
        with patch("app.routers.assistant.fetch_catalog", return_value=_catalog()):
            ok = client.post(
                "/assistant/chat",
                json={"message": "I need something elegant for a wedding under 8000."},
            )
            assert ok.status_code == 200
            data = ok.json()
            assert data["detectedIntent"] == "occasion_planning"
            assert len(data["recommendedProducts"]) >= 1

            blank = client.post("/assistant/chat", json={"message": "   "})
            assert blank.status_code == 400

        empty = client.post("/assistant/chat", json={"message": ""})
        assert empty.status_code == 400
    finally:
        app.dependency_overrides.clear()
