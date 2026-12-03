-- For non-Docker setups: replace CHANGE_ME_DB_PASSWORD with a strong password,
-- then set the same value as DB_PASSWORD for the backend.
CREATE DATABASE IF NOT EXISTS trustgraph CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'trustgraph'@'%' IDENTIFIED BY 'CHANGE_ME_DB_PASSWORD';
ALTER USER 'trustgraph'@'%' IDENTIFIED BY 'CHANGE_ME_DB_PASSWORD';
GRANT ALL PRIVILEGES ON trustgraph.* TO 'trustgraph'@'%';
FLUSH PRIVILEGES;
