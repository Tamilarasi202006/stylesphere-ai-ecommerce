"""Fashion Assistant Chat router."""

from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session

from app.database import get_db
from app.models.schemas import AssistantChatRequest, AssistantChatResponse
from app.services.assistant_service import handle_chat_message
from app.services.outfit_service import fetch_catalog

router = APIRouter(prefix="/assistant", tags=["assistant"])


@router.post("/chat", response_model=AssistantChatResponse)
def assistant_chat(
    request: AssistantChatRequest,
    db: Session = Depends(get_db),
) -> AssistantChatResponse:
    catalog = fetch_catalog(db)
    try:
        return handle_chat_message(request.message, catalog)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
