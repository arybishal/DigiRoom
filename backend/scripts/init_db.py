"""Create database tables (create_all). See README 'Migrations' — Alembic
adoption is the documented next step before schema changes in production."""
from app.config import Settings
from app.db import Base, make_engine
from app import models  # noqa: F401  (register tables)

if __name__ == "__main__":
    settings = Settings.from_env()
    Base.metadata.create_all(make_engine(settings.database_url))
    print(f"Tables created for {settings.database_url.split('@')[-1]}")
