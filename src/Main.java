import java.io.FileWriter;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.concurrent.TimeUnit;

public class Main {
    private static final String RULE = "------------------------------------------------------------------------";
    private static final String GREEN = "\u001B[32m";
    private static final String RED = "\u001B[31m";
    private static final String YELLOW = "\u001B[33m";
    private static final String RESET = "\u001B[0m";
    private static final boolean USE_COLOR = System.console() != null
            && System.getenv("NO_COLOR") == null && !"dumb".equals(System.getenv("TERM"))
            && (System.getenv("TERM") != null || System.getenv("WT_SESSION") != null);
    private static final long QUOTE_VALIDITY_SECONDS = 15;
    private static final double DEFAULT_QUANTITY = 0.01;
    private static final String CSV_FILE = "trade_history.csv";
    private static final Comparator<Trade> HIGHEST_PROFIT =
            Comparator.comparingDouble(Trade::getProfit).reversed();

    private final Scanner scanner = new Scanner(System.in);
    private final Market market = new Market();
    private final Database database;
    private final Portfolio portfolio;
    private final Arbitrage arbitrage;

    public Main(Database database) {
        this.database = database;
        portfolio = new Portfolio(market, database);
        arbitrage = new Arbitrage(portfolio);
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.US);
        heading("ARBITRIX 2.0  |  Market Arbitrage Simulator");
        System.out.println("  Loading paper-trading wallets from MySQL...");
        try (Database database = new Database()) {
            new Main(database).run();
        } catch (IOException | SQLException e) {
            message(RED, "Error: " + e.getMessage());
        }
        heading("ARBITRIX CLOSED");
    }

    private void run() throws SQLException {
        try {
            portfolio.loadBalances();
            market.startMarket();
            message(GREEN, "Wallets loaded. Market started.");
            showMenu();
            while (true) {
                String choice = input("Enter your choice: ");
                if (choice == null || choice.equals("0")) {
                    return;
                }
                if (!choice.matches("[1-6]")) {
                    message(YELLOW, "Choose a menu option from 0 to 6.");
                    continue;
                }
                try {
                    switch (choice) {
                        case "1": showMarketPrices(); break;
                        case "2": handleTrade(); break;
                        case "3": showPortfolio(); break;
                        case "4": showTradeHistory(); break;
                        case "5": toggleMarket(); break;
                        case "6": resetSimulation(); break;
                    }
                } catch (InvalidTradeException e) {
                    message(RED, e.getMessage());
                }
                showMenu();
            }
        } finally {
            market.stopMarket();
            scanner.close();
        }
    }

    private static void heading(String title) {
        System.out.printf("%n%s%n  %s%n%s%n", RULE, title, RULE);
    }

    private static void message(String color, String text) {
        System.out.println("  " + (USE_COLOR && !color.isEmpty() ? color + text + RESET : text));
    }

    private String marketStatus() {
        return market.isRunning() ? "RUNNING" : "STOPPED";
    }

    private void showMenu() {
        heading("MAIN MENU");
        System.out.printf("  %-30s Database: CONNECTED%n%n", "Market: " + marketStatus());
        System.out.println("  1. View Market Prices\n  2. Find & Execute Arbitrage\n  3. View Portfolio");
        System.out.println("  4. Trade History & Reports\n  5. Start / Stop Market\n  6. Reset Simulation");
        System.out.println("\n  0. Exit");
        System.out.println(RULE);
    }

    private void showMarketPrices() {
        ArrayList<Exchange> exchanges = market.getExchanges();
        double lowest = exchanges.stream().mapToDouble(Exchange::getPrice).min().getAsDouble();
        double highest = exchanges.stream().mapToDouble(Exchange::getPrice).max().getAsDouble();

        heading("CURRENT MARKET PRICES");
        System.out.printf("  %-18s %20s   %s%n", "Exchange", "BTC Price (USDT)", "Position");
        System.out.println(RULE);
        for (Exchange exchange : exchanges) {
            double price = exchange.getPrice();
            String position = "--";
            if (lowest == highest) {
                position = "All tied";
            } else if (price == lowest) {
                position = "Lowest";
            } else if (price == highest) {
                position = "Highest";
            }
            System.out.printf("  %-18s %,20.2f   %s%n", exchange.getName(), price, position);
        }
        System.out.printf("%n  Market: %s | Price update interval: %d seconds%n",
                marketStatus(), MarketFeed.UPDATE_INTERVAL_SECONDS);
    }

    private String input(String prompt) {
        System.out.print("  " + prompt);
        System.out.flush();
        return scanner.hasNextLine() ? scanner.nextLine().trim() : null;
    }

    private boolean confirm(String prompt) {
        while (true) {
            String answer = input(prompt);
            if (answer == null || answer.equalsIgnoreCase("n")) {
                return false;
            }
            if (answer.equalsIgnoreCase("y")) {
                return true;
            }
            message(YELLOW, "Enter Y to confirm or N to cancel.");
        }
    }

    private double readQuantity(String value) throws InvalidTradeException {
        if (value.isEmpty()) {
            return DEFAULT_QUANTITY;
        }
        if (!value.matches("[0-9]+(\\.[0-9]{1,8})?|\\.[0-9]{1,8}")) {
            throw new InvalidTradeException("Enter a positive BTC quantity with up to 8 decimal places.");
        }
        double quantity = Double.parseDouble(value);
        Arbitrage.validateQuantity(quantity);
        return quantity;
    }

    private void showTradeDetails(String title, Trade trade) {
        double quantity = trade.getQuantity();
        double buyingAmount = Portfolio.roundMoney(trade.getBuyPrice() * quantity);
        double sellingAmount = Portfolio.roundMoney(trade.getSellPrice() * quantity);
        heading(title);
        System.out.printf("  %-27s %16s%n", "Buy From", trade.getBuyExchange());
        System.out.printf("  %-27s %16s%n", "Sell At", trade.getSellExchange());
        System.out.printf("  %-27s %16.8f BTC%n", "Quantity", quantity);
        System.out.printf("  %-27s %,16.2f USDT/BTC%n", "Buying Price", trade.getBuyPrice());
        System.out.printf("  %-27s %,16.2f USDT/BTC%n", "Selling Price", trade.getSellPrice());
        System.out.println(RULE);
        System.out.printf("  %-27s %,16.6f USDT%n", "Buying Cost (Before Fees)", buyingAmount);
        System.out.printf("  %-27s %,16.6f USDT%n", "Selling Revenue (Gross)", sellingAmount);
        System.out.printf("  %-27s %,16.6f USDT%n", "Gross Profit", sellingAmount - buyingAmount);
        System.out.printf("  %-27s %,16.6f USDT%n", "Total Trading Fees", trade.getFees());
        System.out.println(RULE);
        message(GREEN, String.format("%-27s %+,16.6f USDT", "NET PROFIT", trade.getProfit()));
    }

    private void handleTrade() throws InvalidTradeException, SQLException {
        if (!market.isRunning()) {
            throw new InvalidTradeException("The market is stopped. Start it from the main menu before trading.");
        }
        heading("FIND ARBITRAGE");
        String value = input("BTC quantity (Enter for " + DEFAULT_QUANTITY + "): ");
        if (value == null) {
            return;
        }
        double quantity = readQuantity(value);
        Trade trade = arbitrage.findBestOpportunity(market.getExchanges(), quantity);
        if (trade == null) {
            message(YELLOW, "No profitable trade fits your balances at this quantity.");
            return;
        }

        String title = "BEST ARBITRAGE OPPORTUNITY";
        while (true) {
            showTradeDetails(title, trade);
            System.out.printf("%n  Paper-trade quote guaranteed for %d seconds from display.%n",
                    QUOTE_VALIDITY_SECONDS);
            long displayedAt = System.nanoTime();
            if (!confirm("Execute this trade? (Y/N): ")) {
                message(YELLOW, "Trade cancelled.");
                return;
            }
            boolean expired = System.nanoTime() - displayedAt >= TimeUnit.SECONDS.toNanos(QUOTE_VALIDITY_SECONDS);
            ArrayList<Exchange> snapshot = market.getExchanges();
            if (expired) {
                Trade updated = arbitrage.recheck(trade, snapshot);
                if (updated.getBuyPrice() != trade.getBuyPrice() || updated.getSellPrice() != trade.getSellPrice()
                        || updated.getProfit() != trade.getProfit()) {
                    message(YELLOW, "The quote expired and prices changed. Review and confirm the revised quote.");
                    trade = updated;
                    title = "REVISED ARBITRAGE QUOTE";
                    continue;
                }
            }
            arbitrage.executeTrade(trade, snapshot);
            showTradeDetails("TRADE COMPLETED", trade);
            message(GREEN, "Wallet balances updated and trade saved to MySQL.");
            return;
        }
    }

    private void showPortfolio() throws SQLException {
        ArrayList<Exchange> exchanges = market.getExchanges();
        ArrayList<Trade> trades = database.getTradeHistory();
        heading("YOUR PORTFOLIO");
        System.out.printf("  %-16s %22s %20s%n", "Exchange", "USDT Balance", "BTC Balance");
        System.out.println(RULE);
        String balanceRow = "  %-16s %,22.6f %,20.8f%n";
        for (Exchange exchange : exchanges) {
            System.out.printf(balanceRow, exchange.getName(), exchange.getUsdtBalance(), exchange.getBtcBalance());
        }
        System.out.println(RULE);
        System.out.printf(balanceRow, "TOTAL",
                portfolio.getTotalUsdt(exchanges), portfolio.getTotalBtc(exchanges));
        double profit = trades.stream().mapToDouble(Trade::getProfit).sum();
        message(profit > 0 ? GREEN : "", String.format("%-23s %+,18.6f USDT", "Total Trading Profit", profit));
        System.out.printf("  %-23s %,18d%n", "Completed Trades", trades.size());
    }

    private void showTradeHistory() throws SQLException {
        ArrayList<Trade> trades = database.getTradeHistory();
        while (true) {
            heading("TRADE HISTORY & REPORTS");
            System.out.println("  1. View all trades (newest first)\n  2. Highest profit first");
            System.out.println("  3. Filter by minimum profit\n  4. Top five trades\n  5. Export CSV\n\n  0. Back");
            System.out.println(RULE);
            String choice = input("Choose a report: ");
            if (choice == null || choice.equals("0")) {
                return;
            }
            if (trades.isEmpty() && choice.matches("[1-5]")) {
                message(YELLOW, choice.equals("5") ? "No completed trades to export." : "No completed trades yet.");
                continue;
            }
            switch (choice) {
                case "1": showHistoryTable("ALL COMPLETED TRADES", trades); break;
                case "2": showHistoryTable("HIGHEST PROFIT FIRST", trades.stream().sorted(HIGHEST_PROFIT).toList()); break;
                case "3": filterHistory(trades); break;
                case "4": showHistoryTable("TOP FIVE TRADES", trades.stream().sorted(HIGHEST_PROFIT).limit(5).toList()); break;
                case "5": exportHistory(trades); break;
                default: message(YELLOW, "Choose a report option from 0 to 5.");
            }
        }
    }

    private void filterHistory(ArrayList<Trade> trades) {
        String value = input("Minimum profit (USDT): ");
        if (value == null) {
            return;
        }
        try {
            double minimum = Double.parseDouble(value);
            if (!Double.isFinite(minimum) || minimum < 0) {
                throw new NumberFormatException();
            }
            showHistoryTable("TRADES MATCHING MINIMUM PROFIT",
                    trades.stream().filter(trade -> trade.getProfit() >= minimum).toList());
        } catch (NumberFormatException e) {
            message(YELLOW, "Enter a valid non-negative profit in USDT.");
        }
    }

    private void showHistoryTable(String title, List<Trade> trades) {
        heading(title);
        if (trades.isEmpty()) {
            message(YELLOW, "No trades matched the minimum profit.");
            return;
        }
        System.out.printf("  %4s  %-7s %-7s %10s %13s  %-19s%n",
                "ID", "Buy", "Sell", "BTC", "Profit (USDT)", "Time");
        System.out.println(RULE);
        trades.forEach(System.out::println);
    }

    private void exportHistory(ArrayList<Trade> trades) {
        try (FileWriter writer = new FileWriter(CSV_FILE)) {
            writer.write("ID,Buy exchange,Sell exchange,Quantity BTC,Buy price,Sell price,Fees,Net profit,Time\n");
            for (Trade trade : trades) {
                writer.write(String.format("%d,%s,%s,%.8f,%.6f,%.6f,%.6f,%.6f,%s%n",
                        trade.getId(), trade.getBuyExchange(), trade.getSellExchange(), trade.getQuantity(),
                        trade.getBuyPrice(), trade.getSellPrice(), trade.getFees(), trade.getProfit(), trade.getTime()));
            }
        } catch (IOException e) {
            message(RED, "CSV export failed: " + e.getMessage());
            return;
        }
        message(GREEN, String.format("Exported %d trades to %s in the project folder.", trades.size(), CSV_FILE));
    }

    private void toggleMarket() {
        if (market.isRunning()) {
            market.stopMarket();
            message(YELLOW, "Market stopped. Prices are frozen.");
        } else {
            market.startMarket();
            message(GREEN, "Market started.");
        }
    }

    private void resetSimulation() throws SQLException {
        heading("RESET SIMULATION");
        message(YELLOW, "This clears trade history and restores 10,000 USDT and 0.1 BTC per exchange.");
        if (confirm("Reset the simulation? (Y/N): ")) {
            portfolio.reset();
            message(GREEN, "Simulation reset. Starting balances restored and trade history cleared.");
        } else {
            message(YELLOW, "Reset cancelled.");
        }
    }
}
