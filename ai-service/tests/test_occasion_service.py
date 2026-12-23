"""Unit and endpoint tests for the AI Occasion Planner (no MySQL required)."""

from decimal import Decimal
from unittest.mock import patch
import pytest
from fastapi.testclient import TestClient

from app.database import get_db
from app.main import app
from app.models.schemas import ProductItem
from app.services.occasion_service import plan_occasion_from_catalog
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


def _full_catalog() -> list[ProductItem]:
    return [
        _item(1, "Red Wedding Silk Dress", "Dresses", "4000.00", brand="Zara", color="Red", description="Bridal wedding dress"),
        _item(2, "Out Of Stock Red Dress", "Dresses", "2000.00", brand="Zara", color="Red", stock=0, description="Wedding dress"),
        _item(3, "Crimson Bridal Clutch", "Handbags", "2000.00", brand="Zara", color="Crimson", description="Wedding handbag"),
        _item(4, "Red Party Heels", "Footwear", "2500.00", brand="Zara", color="Red", description="Wedding heels"),
        _item(5, "Gold Temple Earrings", "Jewellery", "1500.00", brand="Zara", color="Gold", description="Wedding jewellery"),
        _item(6, "Classic Red Watch", "Watches", "1800.00", brand="Zara", color="Red", description="Formal watch"),
        _item(7, "Bridal Rose Perfume", "Perfumes", "1200.00", brand="Other", color="Pink", description="Wedding floral scent"),
    ]


def test_normal_recommendation_selects_all_slots_and_remaining_budget():
    # Sum = 4000 + 2000 + 2500 + 1500 + 1800 + 1200 = 13000 -> use 15000 budget
    result = plan_occasion_from_catalog(
        _full_catalog(),
        occasion="Wedding",
        budget=Decimal("15000.00"),
        preferred_color="Red",
        preferred_brand="Zara",
    )

    assert [i.slot for i in result.items] == [
        "Dress",
        "Handbag",
        "Footwear",
        "Jewellery",
        "Watch",
        "Perfume",
    ]
    assert result.totalPrice == Decimal("13000.00")
    assert result.remainingBudget == Decimal("2000.00")
    assert result.recommendationScore > 0


def test_low_budget_drops_lowest_priority_accessories_and_keeps_dress():
    # Dress (4000) + Handbag (2000) + Footwear (2500) = 8500 <= 9000
    # Adding Jewellery (1500) -> 10000 > 9000
    result = plan_occasion_from_catalog(
        _full_catalog(),
        occasion="Wedding",
        budget=Decimal("9000.00"),
        preferred_color="Red",
        preferred_brand="Zara",
    )

    assert [i.slot for i in result.items] == ["Dress", "Handbag", "Footwear"]
    assert result.totalPrice == Decimal("8500.00")
    assert result.remainingBudget == Decimal("500.00")

    # Even if budget < dress price, dress is NEVER removed
    tiny = plan_occasion_from_catalog(
        _full_catalog(),
        occasion="Wedding",
        budget=Decimal("1000.00"),
    )
    assert [i.slot for i in tiny.items] == ["Dress"]
    assert tiny.totalPrice == Decimal("4000.00")
    assert tiny.remainingBudget == Decimal("-3000.00")


def test_no_matching_color_and_no_matching_brand_still_recommends():
    result = plan_occasion_from_catalog(
        _full_catalog(),
        occasion="Wedding",
        budget=Decimal("15000.00"),
        preferred_color="Emerald",
        preferred_brand="UnknownBrand",
    )

    assert len(result.items) == 6
    assert "emerald color preference" not in result.items[0].explanation.lower()
    assert "unknownbrand" not in result.items[0].explanation.lower()


def test_no_accessories_available_returns_dress_only():
    dress_only = [_full_catalog()[0]]
    result = plan_occasion_from_catalog(
        dress_only,
        occasion="Wedding",
        budget=Decimal("10000.00"),
    )

    assert [i.slot for i in result.items] == ["Dress"]
    assert result.totalPrice == Decimal("4000.00")
    assert result.remainingBudget == Decimal("6000.00")


def test_out_of_stock_filtering_and_missing_dress():
    catalog = _full_catalog()
    result = plan_occasion_from_catalog(catalog, occasion="Wedding", budget=Decimal("15000.00"))
    dress = result.items[0].product
    assert dress.id == 1  # id 2 is out of stock and must never be chosen

    no_dress = [p for p in catalog if p.categoryName != "Dresses"]
    with pytest.raises(LookupError):
        plan_occasion_from_catalog(no_dress, occasion="Wedding", budget=Decimal("15000.00"))


def test_explanation_generation_mentions_matching_factors():
    result = plan_occasion_from_catalog(
        _full_catalog(),
        occasion="Wedding",
        budget=Decimal("12000.00"),
        preferred_color="Red",
        preferred_brand="Zara",
    )

    dress_explanation = result.items[0].explanation.lower()
    assert "wedding occasion" in dress_explanation
    assert "red color preference" in dress_explanation
    assert "zara brand preference" in dress_explanation
    assert "remaining budget" in dress_explanation


def test_occasion_endpoint_success_404_and_400_validation():
    def override_get_db():
        yield None

    app.dependency_overrides[get_db] = override_get_db
    client = TestClient(app)

    try:
        with patch("app.routers.recommend.fetch_catalog", return_value=_full_catalog()):
            ok = client.post(
                "/recommend/occasion",
                json={
                    "occasion": "Wedding",
                    "budget": 12000,
                    "preferredColor": "Red",
                    "preferredBrand": "Zara",
                },
            )
            assert ok.status_code == 200
            data = ok.json()
            assert data["occasion"] == "Wedding"
            assert Decimal(data["totalPrice"]) <= Decimal("12000.00")
            assert len(data["items"]) >= 1
            assert data["items"][0]["slot"] == "Dress"

        with patch("app.routers.recommend.fetch_catalog", return_value=[]):
            not_found = client.post(
                "/recommend/occasion",
                json={"occasion": "Wedding", "budget": 5000},
            )
            assert not_found.status_code == 404

            blank_occasion = client.post(
                "/recommend/occasion",
                json={"occasion": "   ", "budget": 5000},
            )
            assert blank_occasion.status_code == 400

        bad_budget = client.post(
            "/recommend/occasion",
            json={"occasion": "Wedding", "budget": -10},
        )
        assert bad_budget.status_code == 400
    finally:
        app.dependency_overrides.clear()
