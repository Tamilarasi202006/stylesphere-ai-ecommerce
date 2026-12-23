"""Read-only MySQL database connection configured via environment variables."""

import os
from urllib.parse import quote_plus
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker, Session
from typing import Generator


def _build_database_url() -> str:
    host = os.getenv("DB_HOST", "localhost")
    port = os.getenv("DB_PORT", "3306")
    user = os.getenv("DB_USER", "")
    password = os.getenv("DB_PASSWORD", "")
    name = os.getenv("DB_NAME", "stylesphere_ai")

    encoded_user = quote_plus(user)
    encoded_password = quote_plus(password)
    return f"mysql+pymysql://{encoded_user}:{encoded_password}@{host}:{port}/{name}?charset=utf8mb4"


_engine = None
_SessionLocal = None


def get_engine():
    global _engine
    if _engine is None:
        _engine = create_engine(
            _build_database_url(),
            pool_pre_ping=True,
            pool_recycle=1800,
        )
    return _engine


def get_db() -> Generator[Session, None, None]:
    """Yields a read-only SQLAlchemy session; never commits writes."""
    global _SessionLocal
    if _SessionLocal is None:
        _SessionLocal = sessionmaker(
            autocommit=False,
            autoflush=False,
            bind=get_engine(),
        )
    db = _SessionLocal()
    try:
        yield db
    finally:
        db.rollback()
        db.close()
