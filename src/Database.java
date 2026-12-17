import java.io.FileReader;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Properties;

public class Database implements AutoCloseable {
    private final Connection connection;

    public Database() throws IOException, SQLException {
        Properties config = new Properties();
        try (FileReader reader = new FileReader("config/db.properties")) {
            config.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            throw new IOException("Cannot read config/db.properties. Check that the file exists and is valid.");
        }
        String url = config.getProperty("db.url", "").trim();
        String user = config.getProperty("db.user", "").trim();
        String password = config.getProperty("db.password");
        if (!url.startsWith("jdbc:mysql://") || user.isEmpty() || password == null) {
            throw new IOException("Check db.url, db.user and db.password in config/db.properties.");
        }
        try {
            DriverManager.getDriver(url);
        } catch (SQLException e) {
            throw new SQLException("MySQL Connector/J was not detected. Place its JAR in lib/.");
        }
        try {
            connection = DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            // Connection errors can include URL details. Report codes without printing credentials.
            throw new SQLException("Could not connect to MySQL (SQL state " + e.getSQLState()
                    + ", code " + e.getErrorCode() + "). Check that MySQL is running, schema.sql was applied,"
                    + " and config/db.properties is correct.");
        }
    }

    public ArrayList<Exchange> loadBalances() throws SQLException {
        ArrayList<Exchange> balances = new ArrayList<>();
        String sql = "SELECT exchange_name, usdt_balance, btc_balance FROM exchange_balances";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String name = rs.getString("exchange_name");
                if (!name.equals("AlphaEx") && !name.equals("BetaEx") && !name.equals("GammaEx")) {
                    throw new SQLException("Unexpected exchange: " + name);
                }
                balances.add(new Exchange(name, 0, rs.getDouble("usdt_balance"), rs.getDouble("btc_balance")));
            }
        } catch (SQLException e) {
            throw new SQLException("Cannot load the saved wallets. Check the exchange_balances table and run schema.sql if needed.", e);
        }
        if (balances.size() != 3) {
            throw new SQLException("Run schema.sql to initialize the three wallets.");
        }
        return balances;
    }

    private void updateBalance(Exchange exchange) throws SQLException {
        String sql = "UPDATE exchange_balances SET usdt_balance = ?, btc_balance = ? WHERE exchange_name = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setDouble(1, exchange.getUsdtBalance());
            ps.setDouble(2, exchange.getBtcBalance());
            ps.setString(3, exchange.getName());
            if (ps.executeUpdate() != 1) {
                throw new SQLException("Wallet update failed: " + exchange.getName());
            }
        }
    }

    public void saveTrade(Trade trade, Exchange buy, Exchange sell) throws SQLException {
        connection.setAutoCommit(false);
        try {
            updateBalance(buy);
            updateBalance(sell);
            String sql = "INSERT INTO trades (buy_exchange, sell_exchange, quantity, buy_price, sell_price, fees, net_profit)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, trade.getBuyExchange());
                ps.setString(2, trade.getSellExchange());
                ps.setDouble(3, trade.getQuantity());
                ps.setDouble(4, trade.getBuyPrice());
                ps.setDouble(5, trade.getSellPrice());
                ps.setDouble(6, trade.getFees());
                ps.setDouble(7, trade.getProfit());
                ps.executeUpdate();
            }
            connection.commit();
        } catch (SQLException e) {
            rollback(e);
            throw e;
        }
        connection.setAutoCommit(true);
    }

    public ArrayList<Trade> getTradeHistory() throws SQLException {
        ArrayList<Trade> trades = new ArrayList<>();
        String sql = "SELECT * FROM trades ORDER BY trade_id DESC";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                trades.add(new Trade(rs.getInt("trade_id"), rs.getString("buy_exchange"),
                        rs.getString("sell_exchange"), rs.getDouble("quantity"), rs.getDouble("buy_price"),
                        rs.getDouble("sell_price"), rs.getDouble("fees"), rs.getDouble("net_profit"),
                        rs.getString("trade_time")));
            }
        }
        return trades;
    }

    public void resetSimulation() throws SQLException {
        connection.setAutoCommit(false);
        try {
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM trades");
                 PreparedStatement reset = connection.prepareStatement(
                         "UPDATE exchange_balances SET usdt_balance = 10000, btc_balance = 0.1")) {
                delete.executeUpdate();
                reset.executeUpdate();
            }
            connection.commit();
        } catch (SQLException e) {
            rollback(e);
            throw e;
        }
        connection.setAutoCommit(true);
    }

    private void rollback(SQLException failure) {
        try {
            connection.rollback();
            // Restoring auto-commit before a successful rollback could commit partial changes.
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            failure.addSuppressed(e);
        }
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
