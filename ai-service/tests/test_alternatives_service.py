"""Unit and endpoint tests for AI Brand Alternatives (no MySQL required)."""

from decimal import Decimal
from unittest.mock import patch
from fastapi.testclient import TestClient

from app.database import get_db
from app.main import app
from app.models.schemas import ProductItem
from app.services.alternatives_service import recommend_alternatives_from_catalog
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
        _item(1, "Red Party Silk Dress", "Dresses", "2000.00", brand="Zara", color="Red", description="Evening party dress"),
        _item(2, "Crimson Party Dress", "Dresses", "2100.00", brand="H&M", color="Crimson", description="Cocktail party dress"),   # best alt: same cat, color family, ±20%, party
        _item(3, "Red Same Brand Dress", "Dresses", "2000.00", brand="Zara", color="Red", description="Evening party dress"),      # same brand -> excluded
        _item(4, "Out Of Stock Alt Dress", "Dresses", "2050.00", brand="Mango", color="Red", stock=0, description="Party dress"),    # OOS -> excluded
        _item(5, "Expensive Blue Dress", "Dresses", "5000.00", brand="Gucci", color="Blue", description="Casual summer"),            # far price & color
        _item(6, "Black Watch", "Watches", "2000.00", brand="Fossil", color="Black", description="Classic watch"),                   # different category
    ]


def test_normal_alternatives_ranks_best_match_and_excludes_same_brand_and_oos():
    catalog = _catalog()
    result = recommend_alternatives_from_catalog(catalog[0], catalog, max_results=5)

    ids = [a.product.id for a in result.alternatives]
    assert 1 not in ids  # never original
    assert 3 not in ids  # same brand excluded when alternatives exist
    assert 4 not in ids  # out of stock excluded
    assert ids[0] == 2   # closest match: Dresses, color family, ±20%, party occasion
    assert "H&M" in result.alternatives[0].explanation
    assert result.alternatives[0].similarityScore > result.alternatives[-1].similarityScore


def test_falls_back_to_same_brand_only_when_no_other_brand_exists():
    only_same_brand = [_catalog()[0], _catalog()[2]]
    result = recommend_alternatives_from_catalog(only_same_brand[0], only_same_brand)
    assert [a.product.id for a in result.alternatives] == [3]


def test_no_alternatives_returns_empty_list():
    solo = [_catalog()[0]]
    result = recommend_alternatives_from_catalog(solo[0], solo)
    assert result.originalProduct.id == 1
    assert result.alternatives == []


def test_category_and_price_range_matching_drive_score():
    catalog = _catalog()
    result = recommend_alternatives_from_catalog(catalog[0], catalog, max_results=5)
    by_id = {a.product.id: a for a in result.alternatives}

    assert by_id[2].similarityScore > by_id[5].similarityScore  # ±20% + color family beats far price
    assert by_id[2].similarityScore > by_id[6].similarityScore  # same category beats different category


def test_alternatives_endpoint_success_404_and_400():
    def override_get_db():
        yield None

    app.dependency_overrides[get_db] = override_get_db
    client = TestClient(app)

    try:
        with patch("app.routers.recommend.fetch_catalog", return_value=_catalog()):
            ok = client.post("/recommend/alternatives", json={"productId": 1, "maxResults": 2})
            assert ok.status_code == 200
            data = ok.json()
            assert data["originalProduct"]["id"] == 1
            assert len(data["alternatives"]) == 2

            missing = client.post("/recommend/alternatives", json={"productId": 999})
            assert missing.status_code == 404

        bad_id = client.post("/recommend/alternatives", json={"productId": 0})
        assert bad_id.status_code == 400

        bad_max = client.post("/recommend/alternatives", json={"productId": 1, "maxResults": 0})
        assert bad_max.status_code == 400
    finally:
        app.dependency_overrides.clear()
