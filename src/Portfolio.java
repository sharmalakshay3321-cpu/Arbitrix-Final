import java.sql.SQLException;
import java.util.ArrayList;

public class Portfolio {
    private final Market market;
    private final Database database;

    public Portfolio(Market market, Database database) {
        this.market = market;
        this.database = database;
    }

    public void loadBalances() throws SQLException {
        for (Exchange exchange : database.loadBalances()) {
            market.updateBalance(exchange);
        }
    }

    public static double roundMoney(double value) {
        return Math.round(value * 1000000) / 1000000.0;
    }

    public static double roundBtc(double value) {
        return Math.round(value * 100000000) / 100000000.0;
    }

    public static boolean hasSufficientFunds(Exchange buy, Exchange sell, double quantity) {
        return buy.getUsdtBalance() >= Arbitrage.buyCost(buy.getPrice(), quantity)
                && sell.getBtcBalance() >= quantity;
    }

    public void saveTrade(Trade trade, Exchange buy, Exchange sell) throws SQLException {
        double cost = Arbitrage.buyCost(trade.getBuyPrice(), trade.getQuantity());
        double revenue = Arbitrage.sellRevenue(trade.getSellPrice(), trade.getQuantity());
        Exchange updatedBuy = new Exchange(buy.getName(), buy.getPrice(),
                roundMoney(buy.getUsdtBalance() - cost), roundBtc(buy.getBtcBalance() + trade.getQuantity()));
        Exchange updatedSell = new Exchange(sell.getName(), sell.getPrice(),
                roundMoney(sell.getUsdtBalance() + revenue), roundBtc(sell.getBtcBalance() - trade.getQuantity()));
        database.saveTrade(trade, updatedBuy, updatedSell);
        // Change memory only after the database transaction commits.
        market.updateBalance(updatedBuy);
        market.updateBalance(updatedSell);
    }

    public double getTotalUsdt(ArrayList<Exchange> exchanges) {
        return exchanges.stream().mapToDouble(Exchange::getUsdtBalance).sum();
    }

    public double getTotalBtc(ArrayList<Exchange> exchanges) {
        return exchanges.stream().mapToDouble(Exchange::getBtcBalance).sum();
    }

    public void reset() throws SQLException {
        database.resetSimulation();
        loadBalances();
    }
}
