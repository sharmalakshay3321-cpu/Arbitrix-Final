import java.sql.SQLException;
import java.util.ArrayList;

public class Arbitrage {
    private static final double FEE_RATE = 0.001;
    private final Portfolio portfolio;

    public Arbitrage(Portfolio portfolio) {
        this.portfolio = portfolio;
    }

    public static double buyCost(double price, double quantity) {
        double amount = Portfolio.roundMoney(price * quantity);
        return Portfolio.roundMoney(amount + Portfolio.roundMoney(amount * FEE_RATE));
    }

    public static double sellRevenue(double price, double quantity) {
        double amount = Portfolio.roundMoney(price * quantity);
        return Portfolio.roundMoney(amount - Portfolio.roundMoney(amount * FEE_RATE));
    }

    public static void validateQuantity(double quantity) throws InvalidTradeException {
        if (!Double.isFinite(quantity) || quantity <= 0 || quantity > 0.3
                || quantity != Portfolio.roundBtc(quantity)) {
            throw new InvalidTradeException("Enter a quantity greater than zero, at most 0.3 BTC, with up to 8 decimals.");
        }
    }

    private Trade quote(Exchange buy, Exchange sell, double quantity) {
        double cost = buyCost(buy.getPrice(), quantity);
        double revenue = sellRevenue(sell.getPrice(), quantity);
        double fees = Portfolio.roundMoney(cost - Portfolio.roundMoney(buy.getPrice() * quantity)
                + Portfolio.roundMoney(sell.getPrice() * quantity) - revenue);
        return new Trade(0, buy.getName(), sell.getName(), quantity, buy.getPrice(), sell.getPrice(),
                fees, Portfolio.roundMoney(revenue - cost), null);
    }

    public Trade findBestOpportunity(ArrayList<Exchange> exchanges, double quantity)
            throws InvalidTradeException {
        validateQuantity(quantity);
        Trade best = null;
        for (Exchange buy : exchanges) {
            for (Exchange sell : exchanges) {
                if (buy.getName().equals(sell.getName())) {
                    continue;
                }
                Trade trade = quote(buy, sell, quantity);
                if (trade.getProfit() > 0 && Portfolio.hasSufficientFunds(buy, sell, quantity)
                        && (best == null || trade.getProfit() > best.getProfit())) {
                    best = trade;
                }
            }
        }
        return best;
    }

    private Exchange findExchange(ArrayList<Exchange> exchanges, String name) {
        for (Exchange exchange : exchanges) {
            if (exchange.getName().equals(name)) {
                return exchange;
            }
        }
        throw new IllegalArgumentException("Unknown exchange: " + name);
    }

    public Trade recheck(Trade trade, ArrayList<Exchange> exchanges) throws InvalidTradeException {
        Exchange buy = findExchange(exchanges, trade.getBuyExchange());
        Exchange sell = findExchange(exchanges, trade.getSellExchange());
        if (!Portfolio.hasSufficientFunds(buy, sell, trade.getQuantity())) {
            throw new InvalidTradeException("Insufficient funds for this trade.");
        }
        Trade updated = quote(buy, sell, trade.getQuantity());
        if (updated.getProfit() <= 0) {
            throw new InvalidTradeException("Trade cancelled: no longer profitable.");
        }
        return updated;
    }

    public void executeTrade(Trade trade, ArrayList<Exchange> snapshot) throws SQLException, InvalidTradeException {
        Trade checked = recheck(trade, snapshot);
        if (checked.getBuyPrice() != trade.getBuyPrice() || checked.getSellPrice() != trade.getSellPrice()) {
            throw new InvalidTradeException("Quote changed. Confirm the updated prices first.");
        }
        portfolio.saveTrade(checked, findExchange(snapshot, checked.getBuyExchange()),
                findExchange(snapshot, checked.getSellExchange()));
    }
}
