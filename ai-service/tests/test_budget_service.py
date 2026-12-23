"""Unit and endpoint tests for the AI Budget Planner (no MySQL required)."""

from decimal import Decimal
from unittest.mock import patch
from fastapi.testclient import TestClient

from app.database import get_db
from app.main import app
from app.models.schemas import ProductItem
from app.services.budget_service import plan_budget_from_catalog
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
    color: str = "Black",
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
        _item(1, "Party Velvet Dress", "Dresses", "2000.00", discount="10.00", brand="Zara", color="Black", description="Evening party dress"),  # eff 1800, save 200
        _item(2, "Black Clutch", "Handbags", "1000.00", discount="20.00", brand="Zara", color="Charcoal", description="Party clutch"),          # eff 800, save 200
        _item(3, "Black Heels", "Footwear", "1500.00", brand="Zara", color="Black", description="Party heels"),                                 # eff 1500
        _item(4, "Silver Earrings", "Jewellery", "600.00", discount="10.00", brand="Other", color="Silver", description="Party sparkle"),       # eff 540, save 60
        _item(5, "Out Of Stock Bag", "Handbags", "500.00", brand="Zara", color="Black", stock=0, description="Party bag"),
        _item(6, "Expensive Watch", "Watches", "10000.00", brand="Zara", color="Black", description="Luxury watch"),
        _item(7, "Second Dress", "Dresses", "1200.00", brand="Other", color="White", description="Casual cotton dress"),
    ]


def test_normal_budget_picks_unique_products_and_computes_savings():
    result = plan_budget_from_catalog(
        _catalog(),
        budget=Decimal("5000.00"),
        preferred_color="Black",
        preferred_brand="Zara",
        occasion="Party",
    )

    ids = [i.product.id for i in result.items]
    assert len(ids) == len(set(ids))  # never repeats a product
    assert 5 not in ids  # out of stock excluded
    assert 6 not in ids  # exceeds budget
    assert result.totalPrice <= Decimal("5000.00")
    assert result.remainingBudget == Decimal("5000.00") - result.totalPrice
    assert result.savingsAmount > Decimal("0.00")
    assert all(i.explanation for i in result.items)


def test_tight_budget_stays_within_limit_and_returns_empty_if_none_fit():
    tight = plan_budget_from_catalog(_catalog(), budget=Decimal("600.00"))
    assert tight.totalPrice <= Decimal("600.00")
    assert [i.product.id for i in tight.items] == [4]
    assert tight.remainingBudget == Decimal("60.00")

    too_small = plan_budget_from_catalog(_catalog(), budget=Decimal("100.00"))
    assert too_small.items == []
    assert too_small.totalPrice == Decimal("0.00")
    assert too_small.remainingBudget == Decimal("100.00")
    assert too_small.savingsAmount == Decimal("0.00")


def test_empty_catalog_returns_empty_bundle():
    result = plan_budget_from_catalog([], budget=Decimal("5000.00"))
    assert result.items == []
    assert result.totalPrice == Decimal("0.00")
    assert result.remainingBudget == Decimal("5000.00")
    assert result.savingsAmount == Decimal("0.00")
    assert result.recommendationScore == 0.0


def test_category_filter_restricts_recommendations():
    result = plan_budget_from_catalog(
        _catalog(),
        budget=Decimal("5000.00"),
        categories=["Handbags", "Jewellery"],
    )

    assert len(result.items) > 0
    for item in result.items:
        assert item.product.categoryName in {"Handbags", "Jewellery"}
    assert all(item.product.stock > 0 for item in result.items)


def test_budget_endpoint_success_and_validation_error():
    def override_get_db():
        yield None

    app.dependency_overrides[get_db] = override_get_db
    client = TestClient(app)

    try:
        with patch("app.routers.recommend.fetch_catalog", return_value=_catalog()):
            ok = client.post(
                "/recommend/budget",
                json={
                    "budget": 5000,
                    "categories": ["Dresses", "Handbags", "Footwear"],
                    "preferredColor": "Black",
                    "preferredBrand": "Zara",
                    "occasion": "Party",
                },
            )
            assert ok.status_code == 200
            data = ok.json()
            assert Decimal(data["totalPrice"]) <= Decimal("5000.00")
            assert len(data["items"]) == 3

        invalid = client.post("/recommend/budget", json={"budget": -100})
        assert invalid.status_code == 400
    finally:
        app.dependency_overrides.clear()
