CREATE DATABASE IF NOT EXISTS arbitrix;
USE arbitrix;

CREATE TABLE IF NOT EXISTS exchange_balances (
    exchange_name VARCHAR(30) PRIMARY KEY,
    usdt_balance DECIMAL(18,6) NOT NULL CHECK (usdt_balance >= 0),
    btc_balance DECIMAL(16,8) NOT NULL CHECK (btc_balance >= 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS trades (
    trade_id INT AUTO_INCREMENT PRIMARY KEY,
    buy_exchange VARCHAR(30) NOT NULL,
    sell_exchange VARCHAR(30) NOT NULL,
    quantity DECIMAL(16,8) NOT NULL CHECK (quantity > 0),
    buy_price DECIMAL(18,6) NOT NULL,
    sell_price DECIMAL(18,6) NOT NULL,
    fees DECIMAL(18,6) NOT NULL,
    net_profit DECIMAL(18,6) NOT NULL CHECK (net_profit > 0),
    trade_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (buy_exchange) REFERENCES exchange_balances(exchange_name),
    FOREIGN KEY (sell_exchange) REFERENCES exchange_balances(exchange_name),
    CHECK (buy_exchange <> sell_exchange)
) ENGINE=InnoDB;

INSERT IGNORE INTO exchange_balances VALUES
    ('AlphaEx', 10000, 0.1),
    ('BetaEx', 10000, 0.1),
    ('GammaEx', 10000, 0.1);
