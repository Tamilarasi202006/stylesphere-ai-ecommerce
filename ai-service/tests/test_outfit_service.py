"""Unit tests for rule-based outfit scoring, budget pruning, and FastAPI routes (no DB required)."""

from decimal import Decimal
from unittest.mock import patch
from fastapi.testclient import TestClient

from app.database import get_db
from app.main import app
from app.models.schemas import ProductItem
from app.services.outfit_service import (
    compute_effective_price,
    derive_occasion,
    recommend_outfit_from_catalog,
    score_candidate,
)


def _make_product(
    id: int,
    name: str,
    category: str,
    price: str,
    *,
    discount: str = "0.00",
    stock: int = 5,
    brand: str = "StyleCo",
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


def _sample_catalog() -> list[ProductItem]:
    return [
        _make_product(1, "Party Velvet Dress", "Dresses", "1000.00", brand="Luxe", color="Black", description="Evening party dress"),
        _make_product(2, "Black Leather Clutch", "Handbags", "900.00", brand="Luxe", color="Charcoal", description="Sleek party clutch"),
        _make_product(3, "Beige Tote Bag", "Handbags", "2500.00", brand="Other", color="Beige", description="Casual beach bag"),
        _make_product(4, "Black Stiletto Heels", "Footwear", "1100.00", brand="Luxe", color="Black", description="Party night heels"),
        _make_product(5, "Out of Stock Boots", "Footwear", "1000.00", brand="Luxe", color="Black", stock=0),
        _make_product(6, "Silver Earrings", "Jewellery", "500.00", brand="GemCo", color="Silver", description="Minimal"),
        _make_product(7, "Gold Wrist Watch", "Watches", "1500.00", brand="TimeCo", color="Gold", description="Classic watch"),
        _make_product(8, "Party Hair Clip", "Accessories", "300.00", brand="Luxe", color="Black", description="Party sparkle"),
    ]


def test_effective_price_with_discount():
    assert compute_effective_price(Decimal("1000.00"), Decimal("15.00")) == Decimal("850.00")
    assert compute_effective_price(Decimal("33.33"), Decimal("15.00")) == Decimal("28.33")


def test_scoring_prefers_same_color_family_brand_and_occasion():
    catalog = _sample_catalog()
    anchor = catalog[0]
    good_bag = catalog[1]   # Charcoal (same dark family), Luxe brand, party keyword, close price
    bad_bag = catalog[2]    # Beige, Other brand, casual, far price
    oos_shoe = catalog[4]   # Out of stock

    assert score_candidate(anchor, good_bag, "party") > score_candidate(anchor, bad_bag, "party")
    assert score_candidate(anchor, oos_shoe, "party") == -1.0


def test_derive_occasion_from_keywords():
    anchor = _sample_catalog()[0]
    assert derive_occasion(anchor) == "party"


def test_recommend_skips_missing_slots_and_excludes_out_of_stock():
    catalog = _sample_catalog()
    result = recommend_outfit_from_catalog(catalog[0], catalog, occasion="party")

    slot_names = [s.slot for s in result.slots]
    assert slot_names == ["Handbags", "Footwear", "Jewellery", "Watches", "Accessories"]
    # Perfumes, Beauty Products, Sunglasses have no products -> skipped
    assert "Perfumes" not in slot_names
    # Out-of-stock boots must never be picked
    footwear = next(s.product for s in result.slots if s.slot == "Footwear")
    assert footwear.id == 4


def test_budget_drops_lowest_priority_slots_first():
    catalog = _sample_catalog()
    # Anchor (1000) + Handbags (900) + Footwear (1100) = 3000.00
    # Adding Jewellery (500) would push to 3500.00 > budget 3100.00
    result = recommend_outfit_from_catalog(
        catalog[0], catalog, occasion="party", budget=Decimal("3100.00")
    )

    assert [s.slot for s in result.slots] == ["Handbags", "Footwear"]
    assert result.totalPrice == Decimal("3000.00")
    assert result.totalPrice <= Decimal("3100.00")


def test_health_and_recommend_endpoints():
    def override_get_db():
        yield None

    app.dependency_overrides[get_db] = override_get_db
    client = TestClient(app)

    try:
        health = client.get("/health")
        assert health.status_code == 200
        assert health.json() == {"status": "UP"}

        with patch("app.routers.recommend.fetch_catalog", return_value=_sample_catalog()):
            ok = client.post("/recommend/outfit", json={"productId": 1, "occasion": "party"})
            assert ok.status_code == 200
            body = ok.json()
            assert body["anchor"]["id"] == 1
            assert len(body["slots"]) == 5

            missing = client.post("/recommend/outfit", json={"productId": 999})
            assert missing.status_code == 404

        invalid = client.post("/recommend/outfit", json={"productId": -1})
        assert invalid.status_code == 400
    finally:
        app.dependency_overrides.clear()
