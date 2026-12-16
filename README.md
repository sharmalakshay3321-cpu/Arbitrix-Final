# Arbitrix 2.0

Arbitrix is a single-user Java console simulator for Bitcoin arbitrage. Three fictional exchanges each publish one BTC price in USDT. You can compare prices, review a paper-trade quote, and track the resulting wallet balances and trade history in MySQL.

## Setup

1. Install JDK 17 or later and MySQL Server 8.0.16 or later. Check that `java` and `javac` are available in your terminal.
2. Place the platform-independent [MySQL Connector/J](https://dev.mysql.com/downloads/connector/j/) JAR in `lib/`. Use the existing JAR if it is already present. Connector/J is the only external Java dependency.
3. Start MySQL and run `schema.sql` in MySQL Workbench or with `mysql -u root -p < schema.sql` from the project directory. The script creates the `arbitrix` database, two tables and any missing starting wallet rows. Rerunning it preserves existing balances and trades.
4. Set `db.url`, `db.user` and `db.password` in `config/db.properties`. A typical local URL is `jdbc:mysql://localhost:3306/arbitrix`. Use your local MySQL credentials and keep the file private. If you use a different database name, update both database statements at the top of `schema.sql` and the URL.
5. Run one application instance per database. For reset or rollback testing, create a separate database and point a test copy of the configuration at it.

### macOS

Run `./run.command` from Terminal or double-click it in Finder. If needed, make it executable first with `chmod +x run.command`.

These commands compile and run the project from its root.

```sh
mkdir -p out
javac --release 17 -cp "lib/*" -d out src/*.java
java -cp "out:lib/*" Main
```

### Windows

Double-click `run.bat` or run it from Command Prompt in the project root. The equivalent commands follow.

```bat
if not exist out mkdir out
javac --release 17 -cp "lib/*" -d out src\*.java
java -cp "out;lib/*" Main
```

Both launchers compile directly with `javac`. Keep the working directory at the project root when running manually so Java can find `config/db.properties`.

## Features

- **Market prices** show the lowest and highest exchanges. Three independent `Runnable` workers generate prices between 66,700 and 67,300 USDT per BTC every **15 seconds**. Stop freezes prices and joins the workers. Restart creates a fresh set of workers.
- **Find & Execute Arbitrage** compares all six buy/sell pairs for a chosen quantity. Press Enter for 0.01 BTC or enter a positive quantity with up to eight decimal places and a maximum of 0.3 BTC. The quote shows the trade direction, prices, fees and net profit. Each side charges 0.1%. Depending on prices, fees and balances, there may be no available trade.
- **Portfolio** shows all three wallets, aggregate BTC and USDT, realized net trading profit and the completed trade count. Each exchange starts with 10,000 USDT and 0.1 BTC. USDT is rounded to six decimal places and BTC to eight.
- **Trade History & Reports** lists trades newest first, sorts them by profit, filters by a minimum profit or shows the top five. CSV export writes all completed trades to `trade_history.csv` in the project directory and overwrites the previous export on success. Empty history leaves the existing CSV alone.
- **Reset** requires confirmation and clears the database trade history while restoring the starting balances in the same transaction. Any previously exported CSV is retained.
- **Exit** stops and joins the market workers and closes the database connection. The application also exits after a database operation fails. ANSI status colors are optional. Redirected output, `TERM=dumb` and environments with `NO_COLOR` use plain text.

## How the quote works

The console starts a **15-second window when it displays the quote**. If you approve within that window, Arbitrix uses the displayed buy and sell prices, quantity, fees and profit even if market prices have moved. It still checks the buying wallet's USDT and the selling wallet's BTC against the displayed trade.

If you approve after the window, Arbitrix checks the same exchanges and quantity at current prices. An identical quote can proceed. A profitable and affordable quote with revised prices or profit needs a new approval and gets its own 15-second window. An unprofitable or unaffordable quote is cancelled with a reason. Choose the arbitrage menu option again to search for another trade.

The price guarantee is a paper-trading rule for the simulator. The market workers continue updating while you read the quote, and real exchanges do not guarantee simulated arbitrage prices.

## Project structure

| Path | Role |
|---|---|
| `src/Main.java` | Console navigation, quote confirmation, Stream API reports and CSV export |
| `src/Market.java`, `src/MarketFeed.java` | Thread lifecycle, synchronization, price generation and snapshots |
| `src/Arbitrage.java`, `src/Portfolio.java` | Pair selection, fee calculations, wallet validation and balances |
| `src/Exchange.java`, `src/Trade.java`, `src/InvalidTradeException.java` | Domain classes and checked exception |
| `src/Database.java` | FileReader configuration, JDBC CRUD and transactions |
| `config/db.properties`, `lib/`, `schema.sql` | Local connection settings, driver and schema |
| `run.command`, `run.bat` | macOS and Windows launchers |
| `TEST_RESULTS.txt`, `CHANGELOG.md` | Phase 06 verification and changes |
