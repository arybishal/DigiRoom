"""SQLAlchemy engine/session setup.

Default local-dev database is SQLite (``sqlite:///./data/app.db``). The same
models run on PostgreSQL by setting ``DATABASE_URL=postgresql+psycopg://...``
(requires the psycopg driver, not bundled for local dev). Schema creation is
``create_all`` for now; see README "Migrations" for the honest status and the
Alembic adoption path.
"""
from __future__ import annotations

from sqlalchemy import create_engine
from sqlalchemy.orm import DeclarativeBase, sessionmaker


class Base(DeclarativeBase):
    pass


def make_engine(database_url: str):
    connect_args = {"check_same_thread": False} if database_url.startswith("sqlite") else {}
    return create_engine(database_url, connect_args=connect_args, pool_pre_ping=True)


def make_session_factory(engine):
    return sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)
