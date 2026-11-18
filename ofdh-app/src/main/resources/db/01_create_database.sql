-- OFDH (SaigonBite Online Food Delivery Hub Platform)
-- i. Create database. Run once as a PostgreSQL superuser:  psql -d postgres -f 01_create_database.sql
-- Author: 523H0009 (Le Duy Hai Dang)
-- The default profile of the application uses an in-memory H2 database in PostgreSQL mode instead,
-- so this script is needed only for the "postgres" profile (see the Readme).

CREATE ROLE ofdh_app LOGIN PASSWORD 'ofdh_demo';
CREATE DATABASE saigonbite OWNER ofdh_app ENCODING 'UTF8' TEMPLATE template0;
