"""FastAPI entry point for the StyleSphere AI read-only recommendation service."""

from fastapi import FastAPI, Request
from fastapi.encoders import jsonable_encoder
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

from app.models.schemas import HealthResponse
from app.routers import assistant, recommend, stylist_v2

app = FastAPI(
    title="StyleSphere AI Service",
    version="1.0.0",
    description="Rule-based outfit recommendation microservice (read-only MySQL).",
)


@app.exception_handler(RequestValidationError)
async def validation_exception_handler(request: Request, exc: RequestValidationError):
    """Returns 400 Bad Request for invalid payloads as required by the API contract."""
    return JSONResponse(
        status_code=400,
        content={"detail": "Invalid request input", "errors": jsonable_encoder(exc.errors())},
    )


@app.get("/health", response_model=HealthResponse, tags=["health"])
def health() -> HealthResponse:
    return HealthResponse(status="UP")


app.include_router(recommend.router)
app.include_router(assistant.router)
app.include_router(stylist_v2.router)
