-- Run as a PostgreSQL superuser (e.g., postgres) when using a local PostgreSQL installation instead of Docker Compose:
-- psql -U postgres -h localhost -f infrastructure/local-postgres-setup.sql

DO
$$
BEGIN
   IF NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'tradeiq_user') THEN
      CREATE ROLE tradeiq_user LOGIN PASSWORD 'tradeiq_local_dev_password';
   ELSE
      ALTER ROLE tradeiq_user WITH LOGIN PASSWORD 'tradeiq_local_dev_password';
   END IF;
END
$$;

SELECT 'CREATE DATABASE tradeiq OWNER tradeiq_user'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'tradeiq')\gexec

GRANT ALL PRIVILEGES ON DATABASE tradeiq TO tradeiq_user;
