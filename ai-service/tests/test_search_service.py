"""Unit and endpoint tests for Smart Natural Language Search (no MySQL required)."""

from decimal import Decimal
from unittest.mock import patch
from fastapi.testclient import TestClient

from app.database import get_db
from app.main import app
from app.models.schemas import ProductItem
from app.services.outfit_service import compute_effective_price
from app.services.search_service import parse_query, search_catalog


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
        _item(1, "Red Silk Party Dress", "Dresses", "2500.00", brand="Zara", color="Red", description="Evening party dress"),
        _item(2, "Red Expensive Dress", "Dresses", "5000.00", brand="Zara", color="Red", description="Bridal party dress"),
        _item(3, "Black Party Dress", "Dresses", "2000.00", brand="H&M", color="Black", description="Cocktail party dress"),
        _item(4, "Out Of Stock Red Dress", "Dresses", "1800.00", brand="Zara", color="Red", stock=0, description="Party dress"),
        _item(5, "Gold Classic Watch", "Watches", "1500.00", brand="Fossil", color="Gold", description="Formal office watch"),
    ]


def test_parse_query_extracts_all_structured_filters():
    parsed = parse_query("red silk party dress under 3000 from zara", _catalog())
    assert parsed.color == "red"
    assert parsed.occasion == "party"
    assert parsed.category == "Dresses"
    assert parsed.brand == "Zara"
    assert parsed.maxPrice == Decimal("3000")
    assert parsed.minPrice is None
    assert "silk" in parsed.keywords


def test_parse_query_extracts_min_and_max_price_phrases():
    parsed_below = parse_query("watch below 2000", _catalog())
    assert parsed_below.maxPrice == Decimal("2000")
    assert parsed_below.category == "Watches"

    parsed_less = parse_query("dress less than 2500", _catalog())
    assert parsed_less.maxPrice == Decimal("2500")

    parsed_above = parse_query("dress above 2000 over 1500", _catalog())
    assert parsed_above.minPrice is not None


def test_search_filters_by_price_brand_and_excludes_out_of_stock():
    result = search_catalog("red party dress under 3000 from zara", _catalog(), max_results=10)
    assert result.totalMatches == 1
    assert result.results[0].product.id == 1
    assert "matches Dresses category" in result.results[0].explanation
    assert "from Zara" in result.results[0].explanation


def test_search_returns_empty_list_when_nothing_matches():
    result = search_catalog("purple handbag under 500 from unknownbrand", _catalog())
    assert result.totalMatches == 0
    assert result.results == []


def test_search_endpoint_success_and_validation_error():
    def override_get_db():
        yield None

    app.dependency_overrides[get_db] = override_get_db
    client = TestClient(app)

    try:
        with patch("app.routers.recommend.fetch_catalog", return_value=_catalog()):
            ok = client.post(
                "/recommend/search",
                json={"query": "red party dress under 3000 from zara", "maxResults": 10},
            )
            assert ok.status_code == 200
            data = ok.json()
            assert data["parsedFilters"]["brand"] == "Zara"
            assert data["totalMatches"] == 1
            assert data["results"][0]["product"]["id"] == 1

            blank = client.post("/recommend/search", json={"query": "   "})
            assert blank.status_code == 400

        empty = client.post("/recommend/search", json={"query": ""})
        assert empty.status_code == 400

        bad_max = client.post("/recommend/search", json={"query": "dress", "maxResults": 0})
        assert bad_max.status_code == 400
    finally:
        app.dependency_overrides.clear()
