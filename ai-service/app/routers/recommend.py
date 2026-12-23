"""Outfit recommendation router."""

from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session

from app.database import get_db
from app.models.schemas import (
    AlternativesRequest,
    AlternativesResponse,
    BudgetPlanRequest,
    BudgetPlanResponse,
    OccasionPlanRequest,
    OccasionPlanResponse,
    OutfitRecommendRequest,
    OutfitRecommendResponse,
    SmartSearchRequest,
    SmartSearchResponse,
)
from app.services.alternatives_service import recommend_alternatives_from_catalog
from app.services.budget_service import plan_budget_from_catalog
from app.services.occasion_service import plan_occasion_from_catalog
from app.services.outfit_service import fetch_catalog, recommend_outfit_from_catalog
from app.services.search_service import search_catalog

router = APIRouter(prefix="/recommend", tags=["recommendations"])


@router.post("/outfit", response_model=OutfitRecommendResponse)
def recommend_outfit(
    request: OutfitRecommendRequest,
    db: Session = Depends(get_db),
) -> OutfitRecommendResponse:
    catalog = fetch_catalog(db)
    anchor = next((item for item in catalog if item.id == request.productId), None)
    if anchor is None:
        raise HTTPException(
            status_code=404,
            detail=f"Product with id {request.productId} not found",
        )

    return recommend_outfit_from_catalog(
        anchor=anchor,
        catalog=catalog,
        occasion=request.occasion,
        budget=request.budget,
    )


@router.post("/occasion", response_model=OccasionPlanResponse)
def recommend_occasion(
    request: OccasionPlanRequest,
    db: Session = Depends(get_db),
) -> OccasionPlanResponse:
    catalog = fetch_catalog(db)
    try:
        return plan_occasion_from_catalog(
            catalog=catalog,
            occasion=request.occasion,
            budget=request.budget,
            preferred_color=request.preferredColor,
            preferred_brand=request.preferredBrand,
        )
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    except LookupError as exc:
        raise HTTPException(status_code=404, detail=str(exc)) from exc


@router.post("/budget", response_model=BudgetPlanResponse)
def recommend_budget(
    request: BudgetPlanRequest,
    db: Session = Depends(get_db),
) -> BudgetPlanResponse:
    catalog = fetch_catalog(db)
    return plan_budget_from_catalog(
        catalog=catalog,
        budget=request.budget,
        categories=request.categories,
        preferred_color=request.preferredColor,
        preferred_brand=request.preferredBrand,
        occasion=request.occasion,
    )


@router.post("/alternatives", response_model=AlternativesResponse)
def recommend_alternatives(
    request: AlternativesRequest,
    db: Session = Depends(get_db),
) -> AlternativesResponse:
    catalog = fetch_catalog(db)
    original = next((item for item in catalog if item.id == request.productId), None)
    if original is None:
        raise HTTPException(
            status_code=404,
            detail=f"Product with id {request.productId} not found",
        )

    return recommend_alternatives_from_catalog(
        original=original,
        catalog=catalog,
        max_results=request.maxResults,
    )


@router.post("/search", response_model=SmartSearchResponse)
def recommend_search(
    request: SmartSearchRequest,
    db: Session = Depends(get_db),
) -> SmartSearchResponse:
    catalog = fetch_catalog(db)
    try:
        return search_catalog(
            query=request.query,
            catalog=catalog,
            max_results=request.maxResults,
        )
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
